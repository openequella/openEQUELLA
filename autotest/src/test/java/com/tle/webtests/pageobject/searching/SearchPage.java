package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.ExpectWaiter;
import com.tle.webtests.pageobject.ReceiptPage;
import com.tle.webtests.pageobject.WaitingPageObject;
import com.tle.webtests.pageobject.remoterepo.RemoteRepoPage;
import com.tle.webtests.pageobject.viewitem.SummaryPage;
import io.github.openequella.pages.search.NewSearchPage;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.ui.ExpectedConditions;

public class SearchPage
    extends AbstractQueryableSearchPage<SearchPage, ItemListPage, ItemSearchResult> {
  // The legacy "within" dropdown maps to the New UI collection selector, where selecting no
  // collection searches all resources.
  private static final String WITHIN_ALL = "Within all resources";

  // The legacy per page values, mapped to the New UI's items per page options.
  private static final Map<String, Integer> PER_PAGE = Map.of("min", 10, "middle", 25, "max", 50);

  @FindBy(id = "cfsa_fd_opener")
  private WebElement favouriteSearch;

  @FindBy(id = "rrsa_b")
  private WebElement searchOtherRepos;

  private SearchTabsPage searchTabs;
  private NewUiQuerySection realQuerySection;

  @FindBy(xpath = "//button[normalize-space(text())='Select summary page']")
  private WebElement selectSummaryPageButton;

  @FindBy(className = "add-to-favourites")
  private WebElement saveSearchOpener;

  @FindBy(id = "sra_share")
  private WebElement shareSearchOpener;

  @FindBy(xpath = "//div[@id='result-type-select']/a[normalize-space(@title) = 'Standard']")
  private WebElement standardLink;

  @FindBy(xpath = "//div[@id='result-type-select']/a[normalize-space(@title) = 'Images']")
  private WebElement imagesLink;

  @FindBy(xpath = "//div[@id='result-type-select']/a[normalize-space(@title) = 'Videos']")
  private WebElement videosLink;

  @FindBy(xpath = "//div[@id='result-type-select']/strong[normalize-space(text()) = 'Standard']")
  private WebElement standardTypeSelected;

  @FindBy(xpath = "//div[@id='result-type-select']/strong[normalize-space(text()) = 'Images']")
  private WebElement imagesTypeSelected;

  @FindBy(xpath = "//div[@id='result-type-select']/strong[normalize-space(text()) = 'Videos']")
  private WebElement videosTypeSelected;

  public SearchPage(PageContext context) {
    super(context);
    setMustBeVisible(false);
    searchTabs = new SearchTabsPage(context);
  }

  // searching.do is served by the New UI search page, so this page object drives it through the
  // New UI search bar and result list. The page is only loaded once its initial search has filled
  // the result list, with results or a "No results found" entry, as anything done before then is
  // overwritten by that search.
  @Override
  protected WebElement findLoadedElement() {
    return $(NewUiItemListPage.SEARCH_RESULT_LIST + " > *").toWebElement();
  }

  @Override
  protected AbstractQuerySection<?> createQuerySection() {
    realQuerySection = new NewUiQuerySection(context);
    return realQuerySection;
  }

  public boolean isSelectButtonExist() {
    return isVisible(selectSummaryPageButton);
  }

  public NewUiQuerySection query() {
    return realQuerySection;
  }

  public SearchTabsPage getSearchTabs() {
    return searchTabs;
  }

  @Override
  public SearchScreenOptions openScreenOptions() {
    return new SearchScreenOptions(resultsPageObject()).open();
  }

  @Override
  public void checkLoaded() throws Error {
    super.checkLoaded();
  }

  public WebElement getSelectedContainer() {
    return driver.findElement(
        By.xpath("id('searchform')//div[contains(@class, 'selectedcontainer')]"));
  }

  @Override
  protected void loadUrl() {
    driver.get(context.getBaseUrl() + "searching.do");
  }

  public ItemListPage search() {
    return querySection.search(resultsPageObject.getUpdateWaiter());
  }

  // The legacy non-live option maps to the New UI status selector: "All" includes non-live items.
  public SearchPage setIncludeNonLive(boolean b) {
    return inRefineControl("StatusSelector", status -> runSearch(() -> newUi().selectStatus(b)));
  }

  // The legacy sort values are the New UI sort order values.
  @Override
  public SearchPage setSort(String sort) {
    return runSearch(
        () -> {
          $("#sort-order-select").click();
          $("li[data-value='" + sort + "']").click();
        });
  }

  @Override
  public boolean ensureSortSelected(String sortOption) {
    return sortOption.equalsIgnoreCase($("#sort-order-select ~ input").getValue());
  }

  // The New UI's wildcard mode, on by default, appends a wildcard to the query, which the legacy
  // search page never did. The browser remembers the mode, so a test that changes it should restore
  // it.
  public SearchPage setWildcardMode(boolean on) {
    SelenideElement wildcardMode = $("#wildcardSearch");
    if (wildcardMode.isSelected() == on) {
      return this;
    }
    // The checkbox is a transparent overlay, so click its label.
    return runSearch(() -> wildcardMode.closest("label").click());
  }

  @Override
  public SearchPage setPerPage(String perPage) {
    return runSearch(
        () -> {
          $(".MuiTablePagination-select").click();
          $("li[data-value='" + PER_PAGE.get(perPage) + "']").click();
        });
  }

  protected void setWithin(String name) {
    getSelectedContainer().click();
    WebElement richDropdown =
        waitForElement(By.xpath("//div[contains(@class,'richdropdown active')]"));
    richDropdown.findElement(By.xpath("ul/li/a[text()=" + quoteXPath(name) + "]")).click();
  }

  public SearchPage setWithinCollection(String collection) {
    return inRefineControl(
        "CollectionSelector",
        selector -> {
          setWithinAll();
          return WITHIN_ALL.equals(collection)
              ? this
              : runSearch(() -> newUi().selectCollection(collection));
        });
  }

  // The selector's Clear button removes every collection with a single search. It only shows while
  // the selector is focused or hovered, and hovering does not work on every browser, so focus its
  // text field, then move the focus on to close the list of collections that opens.
  public SearchPage setWithinAll() {
    return inRefineControl(
        "CollectionSelector",
        selector -> {
          if (selector.$$("[id^='collectionChip-']").isEmpty()) {
            return this;
          }
          SelenideElement input = selector.$("input");
          return runSearch(
              () -> {
                input.click();
                selector.$("button[aria-label='Clear']").click();
                input.sendKeys(Keys.TAB);
              });
        });
  }

  // TODO: OEQ-3150 - Port the callers to NewAdvancedSearchPage, or drop those that
  // AdvancedSearchPageTest already covers.
  public PowerSearchPage setWithinPowerSearch(String powersearch) {
    SearchPage sp = this;
    if (getSelectedWithin().equals(powersearch)) {
      setWithinAll();
      sp = new SearchPage(context).get();
    }
    sp.setWithin(powersearch);
    return new PowerSearchPage(this).get();
  }

  public boolean isImagesLinkAvailable() {
    return driver
            .findElements(By.xpath("//div[@id='result-type-select']/a[@title = 'Images']"))
            .size()
        > 0;
  }

  public String getSelectedWithin() {
    List<String> collections =
        inRefineControl(
            "CollectionSelector", selector -> selector.$$("[id^='collectionChip-']").texts());
    return collections.isEmpty() ? WITHIN_ALL : String.join(", ", collections);
  }

  public SearchPage saveSearchToFavourites(String searchName) {
    saveSearchOpener.click();
    FavouriteSearchIntegrationPage favouriteSearchIntegrationPage =
        new FavouriteSearchIntegrationPage(context);
    return favouriteSearchIntegrationPage.addSearchToFavourite(searchName, this);
  }

  public String getShareSearchUrl() {
    openShare();
    ShareSearchQueryIntegrationPage sharePage = new ShareSearchQueryIntegrationPage(context);
    String shareUrl = sharePage.getSharedUrl();
    shareSearchOpener.click();
    return shareUrl;
  }

  public void saveSearch(String searchName) {
    FavouriteSearchDialog dialog = new FavouriteSearchDialog(context, "cfsa").open();
    ReceiptPage.waiter(
            "Successfully added this search to your favourites", dialog.favourite(searchName, this))
        .get();
  }

  public ShareSearchQuerySection shareSearch() {
    return new ShareSearchQuerySection(context).open();
  }

  public RemoteRepoPage searchOtherRepositories() {
    return new RemoteRepoPage(context).load();
  }

  public static SummaryPage searchAndView(PageContext context, String itemFullName) {
    return new SearchPage(context)
        .load()
        .search('"' + itemFullName + '"')
        .viewFromTitle(itemFullName);
  }

  public static ItemListPage searchExact(PageContext context, String itemFullName) {
    return new SearchPage(context).load().search('"' + itemFullName + '"');
  }

  public SearchPage setOwnerFilter(String owner) {
    return inRefineControl(
        "OwnerSelector", selector -> runSearch(() -> newUi().selectOwner(owner)));
  }

  public SearchPage clearOwnerFilter() {
    return inRefineControl(
        "OwnerSelector",
        selector ->
            runSearch(() -> selector.$("button[aria-label='Clear owner selector']").click()));
  }

  // The New UI owner selector shows the selected owner's username.
  public boolean isOwnerSelected(String owner) {
    return inRefineControl("OwnerSelector", selector -> selector.getText().contains(owner));
  }

  public boolean hasResourceTypeFilter(String filterName) {
    openFilters();
    return isPresent(getByForResourceTypeFilter(filterName));
  }

  private By getByForResourceTypeFilter(String filterName) {
    return By.xpath("//ul[@id='mt']//label[text()=" + quoteXPath(filterName) + "]/../input");
  }

  public SearchPage clearResourceTypeFilters() {
    List<WebElement> webElements = driver.findElements(By.xpath("//ul[@id='mt']//input"));
    webElements.forEach(
        webElement -> {
          if (webElement.isSelected()) {
            webElement.click();
            waiter.until(ExpectedConditions.elementSelectionStateToBe(webElement, false));
          }
        });
    return get();
  }

  public SearchPage checkResourceTypeFilter(String filterName, boolean check) {
    WebElement element = driver.findElement(getByForResourceTypeFilter(filterName));
    if (element.isSelected() != check) {
      element.click();
      waiter.until(ExpectedConditions.elementSelectionStateToBe(element, check));
    }
    return get();
  }

  public boolean isPowerSearch() {
    return isPresent(By.id("searchform-editquery"));
  }

  public PowerSearchPage editQuery() {
    driver.findElement(By.id("searchform-editquery")).click();
    return new PowerSearchPage(this).get();
  }

  public SearchPage clearQuery() {
    if (isPresent(By.id("sq_clearQueryButton"))) {
      WaitingPageObject<ItemListPage> waiter = resultsPageObject.getUpdateWaiter();
      driver.findElement(By.id("sq_clearQueryButton")).click();
      return waitForResultsReload(waiter);
    } else {
      return get();
    }
  }

  @Override
  public ItemListPage resultsPageObject() {
    return new NewUiItemListPage(context);
  }

  public boolean hasFavouriteSearchOption() {
    return isVisible(favouriteSearch);
  }

  public String totalItemFound() {
    return String.valueOf(resultsPageObject.getTotalAvailable());
  }

  public boolean isResultType(String type) {
    return isPresent(By.xpath("id('result-type-select')/input[@value = '" + type + "']"));
  }

  /**
   * @param type
   * @return
   */
  public SearchPage setResultType(String type) {
    WaitingPageObject<SearchPage> pageWaiter = this;
    WaitingPageObject<ItemListPage> resultWaiter = null;
    if (type.toLowerCase().equals("standard") && !isResultType("standard")) {
      resultWaiter = resultsPageObject.getUpdateWaiter();
      pageWaiter = ExpectWaiter.waiter(ExpectedConditions.visibilityOf(standardTypeSelected), this);
      standardLink.click();
    } else if (type.toLowerCase().equals("images") && !isResultType("gallery")) {
      resultWaiter = resultsPageObject.getUpdateWaiter();
      pageWaiter = ExpectWaiter.waiter(ExpectedConditions.visibilityOf(imagesTypeSelected), this);
      imagesLink.click();
    } else if (type.toLowerCase().equals("videos") && !isResultType("video")) {
      resultWaiter = resultsPageObject.getUpdateWaiter();
      pageWaiter = ExpectWaiter.waiter(ExpectedConditions.visibilityOf(videosTypeSelected), this);
      videosLink.click();
    }
    SearchPage ret = pageWaiter.get();
    if (resultWaiter != null) {
      resultWaiter.get();
    }
    return ret;
  }

  // Legacy controls that have a New UI equivalent are driven through the New UI page object.
  private NewSearchPage newUi() {
    return new NewSearchPage(context);
  }

  // Uses a Refine panel control, opening the panel first if it is in a drawer, and closing the
  // drawer again afterwards.
  private <T> T inRefineControl(String id, Function<SelenideElement, T> use) {
    boolean drawerOpened = openRefinePanel();
    try {
      return use.apply(refineControl(id));
    } finally {
      if (drawerOpened) {
        closeRefineDrawer();
      }
    }
  }

  // The panel's "Show more" button, which is only in the page while the panel is.
  private SelenideElement refinePanelExpandButton() {
    return $("#collapsibleRefinePanelButton");
  }

  // The Refine panel sits beside the results on a wide page, but on a narrow one it is in a drawer
  // opened from the result list. Returns whether the drawer had to be opened.
  private boolean openRefinePanel() {
    if (refinePanelExpandButton().exists()) {
      return false;
    }
    $("button[aria-label='Refine search']").click();
    return true;
  }

  // Some controls start in the panel's collapsed part, and its button toggles, so it is only
  // clicked while the control is hidden.
  private SelenideElement refineControl(String id) {
    SelenideElement control = $("#RefineSearchPanel-" + id);
    if (!control.isDisplayed()) {
      refinePanelExpandButton().click();
    }
    return control.shouldBe(visible);
  }

  // The drawer's backdrop covers the page, so it is closed after use. It stays in the page while it
  // slides away, so wait for it to go.
  private void closeRefineDrawer() {
    SelenideElement expandButton = refinePanelExpandButton();
    expandButton.closest("[role=presentation]").$("button[aria-label='Close']").click();
    expandButton.shouldNot(exist);
  }

  // Runs an action that starts a search, then waits for its results.
  private SearchPage runSearch(Runnable action) {
    realQuerySection.applyPendingQuery();
    WaitingPageObject<ItemListPage> waiter = resultsPageObject.getUpdateWaiter();
    action.run();
    return waitForResultsReload(waiter);
  }
}
