package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.EBy;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.WaitingPageObject;
import com.tle.webtests.pageobject.remoterepo.RemoteRepoPage;
import com.tle.webtests.pageobject.viewitem.SummaryPage;
import io.github.openequella.pages.search.NewSearchPage;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class SearchPage
    extends AbstractQueryableSearchPage<SearchPage, ItemListPage, ItemSearchResult> {
  // The legacy "within" dropdown maps to the New UI collection selector, where selecting no
  // collection searches all resources.
  private static final String WITHIN_ALL = "Within all resources";

  private static final String SORT_ORDER_SELECT = "#sort-order-select";

  // The items per page select has no id, but is labelled by its "Items per page" label.
  private static final By ITEMS_PER_PAGE_SELECT = EBy.ariaLabelledBy("Items per page");

  private static final String COLLECTION_CHIP = "[id^='collectionChip-']";

  private NewUiQuerySection realQuerySection;

  @FindBy(xpath = "//button[normalize-space(text())='Select summary page']")
  private WebElement selectSummaryPageButton;

  @FindBy(className = "add-to-favourites")
  private WebElement saveSearchOpener;

  @FindBy(id = "sra_share")
  private WebElement shareSearchOpener;

  public SearchPage(PageContext context) {
    super(context);
    setMustBeVisible(false);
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

  // Legacy features whose callers drive legacy page objects that have no New UI version yet. They
  // fail fast, rather than time out looking for elements that no longer exist.
  private static UnsupportedOperationException notMapped(String feature) {
    return new UnsupportedOperationException(
        feature + " is not mapped to the New UI search page, see OEQ-3150");
  }

  // TODO: OEQ-3150 - The New UI has no screen options; port SearchSettingsTest without them.
  @Override
  public SearchScreenOptions openScreenOptions() {
    throw notMapped("Screen options");
  }

  @Override
  public void checkLoaded() throws Error {
    super.checkLoaded();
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
          $(SORT_ORDER_SELECT).click();
          selectOption(sort).click();
        });
  }

  @Override
  public boolean ensureSortSelected(String sortOption) {
    return sortOption.equalsIgnoreCase($(SORT_ORDER_SELECT + " ~ input").getValue());
  }

  /**
   * Turns the New UI search page's wildcard mode on or off.
   *
   * <p>Wildcard mode, on by default, appends a wildcard to the query, which the legacy search page
   * never did. A test that relies on a query being searched as typed, such as one checking query
   * syntax, turns it off.
   *
   * <p>The browser remembers the mode across page loads, so a test that turns it off should turn it
   * back on afterwards, even if it fails.
   *
   * @param on true to turn wildcard mode on, false to turn it off
   * @return this page, once the search that changing the mode starts has settled
   */
  public SearchPage setWildcardMode(boolean on) {
    SelenideElement wildcardMode = $("#wildcardSearch");
    if (wildcardMode.isSelected() == on) {
      return this;
    }
    // The checkbox is a transparent overlay, so click its label.
    return runSearch(() -> wildcardMode.closest("label").click());
  }

  public SearchPage setPerPage(PerPage perPage) {
    return runSearch(
        () -> {
          $(ITEMS_PER_PAGE_SELECT).click();
          selectOption(perPage.itemsPerPage).click();
        });
  }

  public void setWithinCollection(String collection) {
    clearCollections();
    if (!WITHIN_ALL.equals(collection)) {
      withRefineControl(
          "CollectionSelector", selector -> runSearch(() -> newUi().selectCollection(collection)));
    }
  }

  // In the New UI, searching within all collections means selecting no collection.
  public void setWithinAll() {
    clearCollections();
  }

  // The selector's Clear button removes every collection with a single search. It only shows while
  // the selector is focused or hovered, and hovering does not work on every browser, so its text
  // field is clicked to focus it.
  private void clearCollections() {
    withRefineControl(
        "CollectionSelector",
        selector -> {
          if (selector.$$(COLLECTION_CHIP).isEmpty()) {
            return;
          }
          SelenideElement input = selector.$("input");
          runSearch(
              () -> {
                input.click();
                selector.$("button[aria-label='Clear']").click();
                // Clicking the field also opened its list of collections, which stays open after
                // Clear and covers the controls below it, so later clicks on them would land on the
                // list. Tabbing out of the field closes it.
                input.pressTab();
              });
        });
  }

  // TODO: OEQ-3150 - Port the callers to NewAdvancedSearchPage, or drop those that
  // AdvancedSearchPageTest already covers.
  public PowerSearchPage setWithinPowerSearch(String powersearch) {
    throw notMapped("Power search");
  }

  public boolean isImagesLinkAvailable() {
    return inRefineControl(
        "DisplayModeSelector", modes -> modes.$("button[aria-label='Image gallery']").exists());
  }

  public String getSelectedWithin() {
    List<String> collections =
        inRefineControl("CollectionSelector", selector -> selector.$$(COLLECTION_CHIP).texts());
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
    newUi().addToFavouriteSearch(searchName);
    newUi().verifySnackbarMessage("Search added to favourites");
  }

  // TODO: OEQ-3150 - Port SearchSettingsTest to the New UI share search button.
  public ShareSearchQuerySection shareSearch() {
    throw notMapped("The share search section");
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

  public void setOwnerFilter(String owner) {
    withRefineControl("OwnerSelector", selector -> runSearch(() -> newUi().selectOwner(owner)));
  }

  public void clearOwnerFilter() {
    withRefineControl(
        "OwnerSelector",
        selector ->
            runSearch(() -> selector.$("button[aria-label='Clear owner selector']").click()));
  }

  // The New UI owner selector shows the selected owner's username.
  public boolean isOwnerSelected(String owner) {
    return inRefineControl("OwnerSelector", selector -> selector.getText().contains(owner));
  }

  // TODO: OEQ-3150 - Only PowerSearchTest uses this; remove it with that test.
  public PowerSearchPage editQuery() {
    throw notMapped("Power search");
  }

  // TODO: OEQ-3150 - Only PowerSearchTest uses this; remove it with that test.
  public SearchPage clearQuery() {
    throw notMapped("The clear query button");
  }

  @Override
  public ItemListPage resultsPageObject() {
    return new NewUiItemListPage(context);
  }

  public boolean hasFavouriteSearchOption() {
    return $("button[aria-label='Add search to favourites']").exists();
  }

  public String totalItemFound() {
    return String.valueOf(resultsPageObject.getTotalAvailable());
  }

  // TODO: OEQ-3150 - Port GallerySearchTest to the New UI display mode selector.
  public boolean isResultType(String type) {
    throw notMapped("The result type selector");
  }

  // TODO: OEQ-3150 - Port GallerySearchTest to the New UI display mode selector.
  public SearchPage setResultType(String type) {
    throw notMapped("The result type selector");
  }

  // An option in the open menu of a New UI select, such as the sort order or items per page.
  private SelenideElement selectOption(Object value) {
    return $("[role=listbox]").$("li[data-value='" + value + "']");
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

  // inRefineControl for an action with no result.
  private void withRefineControl(String id, Consumer<SelenideElement> use) {
    inRefineControl(
        id,
        control -> {
          use.accept(control);
          return null;
        });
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

  /** The New UI's items per page options that the tests use. */
  public enum PerPage {
    MIDDLE(25),
    MAX(50);

    private final int itemsPerPage;

    PerPage(int itemsPerPage) {
      this.itemsPerPage = itemsPerPage;
    }
  }
}
