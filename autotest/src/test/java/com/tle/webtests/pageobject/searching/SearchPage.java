package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static io.github.openequella.Locators.byAriaLabel;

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

  @FindBy(className = "add-to-favourites")
  private WebElement saveSearchOpener;

  @FindBy(id = "sra_share")
  private WebElement shareSearchOpener;

  public SearchPage(PageContext context) {
    super(context);
    setMustBeVisible(false);
  }

  public static SummaryPage searchAndView(PageContext context, String itemFullName) {
    return searchExact(context, itemFullName).viewFromTitle(itemFullName);
  }

  public static ItemListPage searchExact(PageContext context, String itemFullName) {
    return new SearchPage(context).load().search('"' + itemFullName + '"');
  }

  @Override
  protected void loadUrl() {
    driver.get(context.getBaseUrl() + NewSearchPage.Path());
  }

  // This page object drives the New UI search page through its search bar and result list. The
  // page is only loaded once its initial search has filled the result list, with results or a
  // "No results found" entry, as anything done before then is overwritten by that search.
  @Override
  protected WebElement findLoadedElement() {
    return $(NewUiItemListPage.SEARCH_RESULT_LIST + " > *").toWebElement();
  }

  @Override
  protected AbstractQuerySection<?> createQuerySection() {
    realQuerySection = new NewUiQuerySection(context);
    return realQuerySection;
  }

  @Override
  public ItemListPage resultsPageObject() {
    return new NewUiItemListPage(context);
  }

  public NewUiQuerySection query() {
    return realQuerySection;
  }

  public ItemListPage search() {
    return querySection.search(resultsPageObject.getUpdateWaiter());
  }

  // The legacy sort values are the New UI sort order values.
  @Override
  public SearchPage setSort(String sort) {
    return waitForResultsAfter(
        () -> {
          $(SORT_ORDER_SELECT).click();
          selectOption(sort).click();
        });
  }

  @Override
  public boolean ensureSortSelected(String sortOption) {
    return sortOption.equalsIgnoreCase($(SORT_ORDER_SELECT + " ~ input").getValue());
  }

  public SearchPage setPerPage(PerPage perPage) {
    return waitForResultsAfter(
        () -> {
          $(ITEMS_PER_PAGE_SELECT).click();
          selectOption(perPage.itemsPerPage).click();
        });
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
    return waitForResultsAfter(() -> wildcardMode.closest("label").click());
  }

  // The legacy non-live option maps to the New UI status selector: "All" includes non-live items.
  public SearchPage setIncludeNonLive(boolean includeNonLive) {
    return refineResults(RefineControl.STATUS, () -> newUi().selectStatus(includeNonLive));
  }

  public void setWithinCollection(String collection) {
    clearCollections();
    if (!WITHIN_ALL.equals(collection)) {
      refineResults(RefineControl.COLLECTION, () -> newUi().selectCollection(collection));
    }
  }

  // In the New UI, searching within all collections means selecting no collection.
  public void setWithinAll() {
    clearCollections();
  }

  public String getSelectedWithin() {
    List<String> collections =
        inRefineControl(RefineControl.COLLECTION, selector -> selector.$$(COLLECTION_CHIP).texts());
    return collections.isEmpty() ? WITHIN_ALL : String.join(", ", collections);
  }

  public void setOwnerFilter(String owner) {
    refineResults(RefineControl.OWNER, () -> newUi().selectOwner(owner));
  }

  public void clearOwnerFilter() {
    Consumer<SelenideElement> clearOwner =
        selector ->
            waitForResultsAfter(() -> selector.$(byAriaLabel("Clear owner selector")).click());
    withRefineControl(RefineControl.OWNER, clearOwner);
  }

  // The New UI owner selector shows the selected owner's username.
  public boolean isOwnerSelected(String owner) {
    return inRefineControl(RefineControl.OWNER, selector -> selector.getText().contains(owner));
  }

  public String totalItemFound() {
    return String.valueOf(resultsPageObject.getTotalAvailable());
  }

  public boolean isImagesLinkAvailable() {
    return inRefineControl(
        RefineControl.DISPLAY_MODE, modes -> modes.$(byAriaLabel("Image gallery")).exists());
  }

  /**
   * Checks whether the search page shows a "Select summary page" button, on any result.
   *
   * <p>In a selection session, each live result has this button unless the selection session
   * settings disable it. Outside a selection session there is none.
   *
   * @return true if at least one result shows the button
   */
  public boolean isSelectButtonExist() {
    return $(NewUiItemSearchResult.SELECT_SUMMARY_PAGE_BUTTON).exists();
  }

  public void saveSearch(String searchName) {
    newUi().addToFavouriteSearch(searchName);
    newUi().verifySnackbarMessage("Search added to favourites");
  }

  public boolean hasFavouriteSearchOption() {
    return $(byAriaLabel("Add search to favourites")).exists();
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

  public RemoteRepoPage searchOtherRepositories() {
    return new RemoteRepoPage(context).load();
  }

  // TODO: OEQ-3150 - The New UI has no screen options; port SearchSettingsTest without them.
  @Override
  public SearchScreenOptions openScreenOptions() {
    throw notMapped("Screen options");
  }

  // TODO: OEQ-3150 - Port the callers to NewAdvancedSearchPage, or drop those that
  // AdvancedSearchPageTest already covers.
  public PowerSearchPage setWithinPowerSearch(String powersearch) {
    throw notMapped("Power search");
  }

  // TODO: OEQ-3150 - Only PowerSearchTest uses this; remove it with that test.
  public PowerSearchPage editQuery() {
    throw notMapped("Power search");
  }

  // TODO: OEQ-3150 - Only PowerSearchTest uses this; remove it with that test.
  public SearchPage clearQuery() {
    throw notMapped("The clear query button");
  }

  // TODO: OEQ-3150 - Port SearchSettingsTest to the New UI share search button.
  public ShareSearchQuerySection shareSearch() {
    throw notMapped("The share search section");
  }

  // TODO: OEQ-3150 - Port GallerySearchTest to the New UI display mode selector.
  public boolean isResultType(String type) {
    throw notMapped("The result type selector");
  }

  // TODO: OEQ-3150 - Port GallerySearchTest to the New UI display mode selector.
  public SearchPage setResultType(String type) {
    throw notMapped("The result type selector");
  }

  // Legacy features whose callers drive legacy page objects that have no New UI version yet. They
  // fail fast, rather than time out looking for elements that no longer exist.
  private static UnsupportedOperationException notMapped(String feature) {
    return new UnsupportedOperationException(
        feature + " is not mapped to the New UI search page, see OEQ-3150");
  }

  // Legacy controls that have a New UI equivalent are driven through the New UI page object.
  private NewSearchPage newUi() {
    return new NewSearchPage(context);
  }

  // An option in the open menu of a New UI select, such as the sort order or items per page.
  private SelenideElement selectOption(Object value) {
    return $("[role=listbox]").$("li[data-value='" + value + "']");
  }

  // Runs an action that updates the search results, such as changing a filter, and waits for the
  // results it brings.
  private SearchPage waitForResultsAfter(Runnable action) {
    action.run();

    WaitingPageObject<ItemListPage> waiter = resultsPageObject.getUpdateWaiter();
    return waitForResultsReload(waiter);
  }

  // Changes a Refine panel control with an action that updates the search results, and waits for
  // them.
  private SearchPage refineResults(RefineControl control, Runnable action) {
    return inRefineControl(control, element -> waitForResultsAfter(action));
  }

  // Uses a Refine panel control, opening the panel first if it is in a drawer, and closing the
  // drawer again afterwards.
  private <T> T inRefineControl(RefineControl control, Function<SelenideElement, T> action) {
    boolean drawerOpened = openRefinePanel();
    try {
      return action.apply(refineControl(control));
    } finally {
      if (drawerOpened) {
        closeRefineDrawer();
      }
    }
  }

  // inRefineControl for an action with no result.
  private void withRefineControl(RefineControl control, Consumer<SelenideElement> action) {
    inRefineControl(
        control,
        element -> {
          action.accept(element);
          return null;
        });
  }

  // The Refine panel sits beside the results on a wide page, but on a narrow one it is in a drawer
  // opened from the result list. Returns whether the drawer had to be opened.
  private boolean openRefinePanel() {
    if (refinePanelExpandButton().exists()) {
      return false;
    }
    $(byAriaLabel("Refine search")).click();
    return true;
  }

  // Some controls start in the panel's collapsed part, and its button toggles, so it is only
  // clicked while the control is hidden.
  private SelenideElement refineControl(RefineControl control) {
    SelenideElement element = $("#RefineSearchPanel-" + control.id);
    if (!element.isDisplayed()) {
      refinePanelExpandButton().click();
    }
    return element.shouldBe(visible);
  }

  // The panel's "Show more" button, which is only in the page while the panel is.
  private SelenideElement refinePanelExpandButton() {
    return $("#collapsibleRefinePanelButton");
  }

  // The drawer's backdrop covers the page, so it is closed after use. It stays in the page while it
  // slides away, so wait for it to go.
  private void closeRefineDrawer() {
    SelenideElement expandButton = refinePanelExpandButton();
    expandButton.closest("[role=presentation]").$(byAriaLabel("Close")).click();
    expandButton.shouldNot(exist);
  }

  private void clearCollections() {
    withRefineControl(RefineControl.COLLECTION, this::pressClearButton);
  }

  // The collection selector's Clear button removes every collection with a single search. It only
  // shows while collections are selected and the selector is focused or hovered. Hovering does not
  // work on every browser, so the selector's text field is clicked to focus it.
  private void pressClearButton(SelenideElement collectionSelector) {
    if (collectionSelector.$$(COLLECTION_CHIP).isEmpty()) {
      return;
    }
    SelenideElement input = collectionSelector.$("input");
    waitForResultsAfter(
        () -> {
          input.click();
          collectionSelector.$(byAriaLabel("Clear")).click();
          // Clicking the field also opened its list of collections, which stays open after Clear
          // and covers the controls below it, so later clicks on them would land on the list.
          // Tabbing out of the field closes it.
          input.pressTab();
        });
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

  /** The Refine panel controls this page uses, by the suffix of their RefineSearchPanel- id. */
  private enum RefineControl {
    STATUS("StatusSelector"),
    COLLECTION("CollectionSelector"),
    OWNER("OwnerSelector"),
    DISPLAY_MODE("DisplayModeSelector");

    private final String id;

    RefineControl(String id) {
      this.id = id;
    }
  }
}
