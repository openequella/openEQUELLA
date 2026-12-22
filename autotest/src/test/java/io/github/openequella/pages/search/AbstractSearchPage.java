package io.github.openequella.pages.search;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byRole;
import static com.codeborne.selenide.Selectors.byText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static io.github.openequella.Locators.byAriaLabel;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.AbstractPage;
import com.tle.webtests.pageobject.PageObject;
import com.tle.webtests.pageobject.viewitem.SummaryPage;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.ui.ExpectedConditions;

/**
 * This class contains common search page elements and operations. It can be extended by different
 * types of search pages, such as NewSearchPage, AdvancedSearchPage, and HierarchicalPage.
 */
public abstract class AbstractSearchPage<T extends PageObject> extends AbstractPage<T> {

  @FindBy(id = "searchBar")
  protected WebElement searchBar;

  @FindBy(xpath = "//button[text()='New search']")
  protected WebElement newSearchButton;

  @FindBy(id = "collapsibleRefinePanelButton")
  protected WebElement collapsibleRefinePanelButton;

  @FindBy(id = "exportSearchResult")
  protected WebElement exportButton;

  public final String searchResultListXpath = "//ul[@data-testid='search-result-list']";

  private final By searchResultListBy = By.xpath(searchResultListXpath);

  private static final String itemByTitleXpath = "//li[.//a[normalize-space()='%s']]";

  private static final String itemButtonXpath = itemByTitleXpath + "//button[@aria-label='%s']";

  protected static final By dialogBy = byRole("dialog");

  /** The button which opens the dialog for saving the current search to favourites. */
  public static final By ADD_SEARCH_TO_FAVOURITES_BUTTON = byAriaLabel("Add search to favourites");

  private static final String SAVE_SEARCH_CONFIRMATION = "Search added to favourites";

  private static final String NO_RESULTS_TEXT = "No results found.";

  public AbstractSearchPage(PageContext context) {
    super(context);
  }

  @Override
  protected WebElement findLoadedElement() {
    // When the Search bar is visible, the page is loaded.
    return searchBar;
  }

  public WebElement getSearchBar() {
    return searchBar;
  }

  /** Gets the current search query from the search bar. */
  public String getQuery() {
    return searchBar.getAttribute("value");
  }

  /** Get the search list element. */
  public WebElement getSearchList() {
    return driver.findElement(searchResultListBy);
  }

  /** Check if the search result list is present. */
  public Boolean hasSearchResultList() {
    return !driver.findElements(searchResultListBy).isEmpty();
  }

  /** Wait until the search result list shows that nothing was found. */
  public void verifyNoResults() {
    $(byText(NO_RESULTS_TEXT)).shouldBe(visible);
  }

  /**
   * Wait until the initial search is completed. When the page is first rendered, there is no
   * element in the result list, and once the search is completed there will be some elements placed
   * in the list. Thus, it will wait for any element display in the list. If you know the exact
   * number of items will be displayed in the search result, you are expected to use the {@link
   * #waitForSearchCompleted(int)} instead.
   */
  public void waitForInitialSearchResult() {
    waiter.until(
        ExpectedConditions.presenceOfAllElementsLocatedBy(
            By.xpath("//ul[@data-testid='search-result-list']/*")));
  }

  /**
   * Click one Item's title link and open the Item Summary page.
   *
   * @param itemTitle The title of an Item.
   */
  public SummaryPage selectItem(String itemTitle) {
    selectLink(itemTitle);
    return new SummaryPage(context).get();
  }

  /**
   * Check if an Item is in the search result.
   *
   * @param itemTitle The title of an Item.
   */
  public boolean hasItem(String itemTitle) {
    return !driver.findElements(By.linkText(itemTitle)).isEmpty();
  }

  /**
   * Check if an Item in the search result is marked as a favourite.
   *
   * @param itemTitle The title of an Item.
   */
  public boolean isItemFavourited(String itemTitle) {
    By favButtonLocator = favouriteButtonLocator(itemTitle, "Remove from favourites");
    return !driver.findElements(favButtonLocator).isEmpty();
  }

  /**
   * Wait until an Item is displayed in the search result.
   *
   * @param itemTitle The title of an Item.
   */
  public WebElement waitForItem(String itemTitle) {
    return waiter.until(ExpectedConditions.visibilityOfElementLocated(By.linkText(itemTitle)));
  }

  /**
   * Wait until the correct number of items are displayed.
   *
   * @param itemCount The expected number of items
   */
  public void waitForSearchCompleted(int itemCount) {
    waiter.until(
        ExpectedConditions.visibilityOfElementLocated(
            By.xpath("//span[text()='Search results (" + itemCount + ")']")));
  }

  /** Wait until the result is rendered. */
  public void waitForSearchCompleted() {
    By loading = By.xpath("//span[@aria-label='Loading search results...']");
    waiter.until(ExpectedConditions.invisibilityOfElementLocated(loading));
  }

  /** Perform a new search. */
  public void newSearch() {
    newSearchButton.click();
    waitForSearchCompleted();
  }

  /**
   * Change the search query.
   *
   * @param query A text used as search query.
   */
  public void changeQuery(String query) {
    searchBar.sendKeys(query);
  }

  public void expandRefineControlPanel() {
    collapsibleRefinePanelButton.click();
  }

  /** Execute an export by clicking the export button. */
  public void export() {
    exportButton.click();
  }

  /** Wait until the Tick icon shows that an export has completed. */
  public void verifyExportCompleted() {
    $("#exportCompleted").shouldBe(visible);
  }

  /**
   * Select Collections by typing keywords in the Selector's TextField.
   *
   * @param collectionNames A list of Collection names
   */
  public void selectCollection(String... collectionNames) {
    WebElement collectionSelector = getRefineControl("CollectionSelector");
    WebElement collectionSelectTextField = collectionSelector.findElement(By.xpath(".//input"));
    for (String name : collectionNames) {
      collectionSelectTextField.sendKeys(name);
      collectionSelectTextField.sendKeys(Keys.DOWN);
      collectionSelectTextField.sendKeys(Keys.ENTER);
    }
    // Press TAB to remove the focus so the Collection dropdown list will disappear.
    collectionSelectTextField.sendKeys(Keys.TAB);
  }

  /**
   * Select one of the date range quick options.
   *
   * @param quickOption The text of a quick option
   */
  public void selectDateRangeQuickOption(String quickOption) {
    WebElement dateRangeSelector = getRefineControl("DateRangeSelector");
    WebElement quickOptionSelector =
        dateRangeSelector.findElement(By.id("date-range-selector-quick-options"));
    quickOptionSelector.click();
    WebElement option = driver.findElement(By.xpath(".//li[@data-value='" + quickOption + "']"));
    option.click();
    // Wait until the popup menu disappears.
    getWaiter()
        .until(ExpectedConditions.invisibilityOfElementLocated(By.className("MuiPopover-root")));
  }

  /**
   * Select a custom date range.
   *
   * @param start The start of a date range
   * @param end The end of a date range
   */
  public void selectCustomDateRange(String start, String end) {
    WebElement dateRangeSelector = getRefineControl("DateRangeSelector");
    WebElement quickOptionSwitch =
        dateRangeSelector.findElement(By.id("modified_date_selector_mode_switch"));
    quickOptionSwitch.click();
    setDatePickerValue(dateRangeSelector, "date-range-selector-start-label", start);
    setDatePickerValue(dateRangeSelector, "date-range-selector-end-label", end);
  }

  /**
   * Select either the Item status of 'LIVE' or 'ALL'.
   *
   * @param allStatus True to select 'ALL'
   */
  public void selectStatus(boolean allStatus) {
    String buttonText = allStatus ? "All" : "Live";
    WebElement statusSelector = getRefineControl("StatusSelector");
    // Normally hidden in the collapsed section of the Refine Panel
    waiter.until(ExpectedConditions.visibilityOf(statusSelector));
    selectFromButtonGroup(statusSelector, buttonText);
  }

  /**
   * Select whether to search attachments or not.
   *
   * @param search True to search attachments.
   */
  public void selectSearchAttachments(boolean search) {
    String buttonText = search ? "Yes" : "No";
    WebElement searchAttachmentsSelector = getRefineControl("SearchAttachmentsSelector");
    // Normally hidden in the collapsed section of the Refine Panel
    waiter.until(ExpectedConditions.visibilityOf(searchAttachmentsSelector));
    selectFromButtonGroup(searchAttachmentsSelector, buttonText);
  }

  /**
   * Select an Owner.
   *
   * @param ownerName The name of an Owner.
   */
  public void selectOwner(String ownerName) {
    WebElement ownerSelector = getRefineControl("OwnerSelector");
    // Click the SELECT button to open the dialog.
    WebElement selectButton = ownerSelector.findElement(By.xpath(".//button[text()='Select']"));
    selectButton.click();
    WebElement ownerSelectDialog = $(dialogBy);
    WebElement ownerQueryInput = ownerSelectDialog.findElement(By.xpath(".//input"));
    // Put a query in and press ENTER to search.
    ownerQueryInput.sendKeys(ownerName);
    ownerQueryInput.sendKeys(Keys.ENTER);
    // Wait until the user search is done.
    getWaiter()
        .until(
            driver ->
                !ownerSelectDialog
                    .findElements(By.xpath(".//ul[@id='item-search-list']/div"))
                    .isEmpty());
    // Click one of found users.
    WebElement owner =
        ownerSelectDialog.findElement(By.xpath(".//span[text()='" + ownerName + "']"));
    owner.click();
    // Press SELECT to close the dialog. Note this is a different SELECT button.
    WebElement confirmButton =
        ownerSelectDialog.findElement(By.xpath(".//button[text()='Select']"));
    confirmButton.click();
    // Wait until the dialog is closed.
    waiter.until(ExpectedConditions.invisibilityOfElementLocated(By.className("MuiDialog-root")));
  }

  /**
   * Select a classification option in the Classifications card in the Refine Panel.
   *
   * @param optionText The text of a classification option.
   */
  public void selectClassification(String optionText) {
    SelenideElement classificationsCard =
        $$("h5").findBy(text("Classifications")).parent().shouldBe(visible);

    SelenideElement option = classificationsCard.$$("p").findBy(text(optionText)).shouldBe(visible);

    option.click();
  }

  /**
   * Returns a By for the aria-label attribute of an attachment link in a search result, given the
   * attachment title.
   *
   * @param text The text to search against to find the name of the attachment within search
   *     results.
   * @return a By for the text.
   */
  private By attachmentLinkByText(String text) {
    return By.xpath(String.format("//*[@aria-label='Attachment link %s']", text));
  }

  /**
   * Give the unique title for a search result, click on the attachments section to display all the
   * attachments.
   *
   * @param itemTitle the unique title of an item to show the attachments for
   */
  public void expandAttachments(String itemTitle) {
    WebElement titleLink = driver.findElement(By.linkText(itemTitle));
    WebElement searchResultItem = titleLink.findElement(By.xpath("ancestor::li[@data-item-id]"));
    String itemUuid = searchResultItem.getAttribute("data-item-id");
    String itemVersion = searchResultItem.getAttribute("data-item-version");

    String id = "attachments-list-" + itemUuid + ":" + itemVersion;
    searchResultItem.findElement(By.id(id)).click();
  }

  /**
   * Waits until the search results contain an Attachment with a name that matches the given text.
   *
   * @param attachmentText the attachment name to be present in the search.
   */
  public void verifyAttachmentDisplayed(String attachmentText) {
    waiter.until(ExpectedConditions.presenceOfElementLocated(attachmentLinkByText(attachmentText)));
  }

  /**
   * Waits until the search results contain no attachments with a name that matches the given text.
   * Uses numberOfElementsToBe(path, 0), as there is no non-presence condition in
   * ExpectedConditions.
   *
   * @param attachmentText the attachment name not to be present in the search.
   */
  public void verifyAttachmentNotDisplayed(String attachmentText) {
    waiter.until(ExpectedConditions.numberOfElementsToBe(attachmentLinkByText(attachmentText), 0));
  }

  /** Verify that the export button is hidden. */
  public void verifyExportButtonNotDisplayed() {
    waiter.until(ExpectedConditions.numberOfElementsToBe(By.id("exportSearchResult"), 0));
  }

  /**
   * Find the snackbar and verify its message.
   *
   * @param message The message expected to be displayed in the snackbar.
   */
  public void verifySnackbarMessage(String message) {
    $("#client-snackbar").shouldBe(visible).shouldHave(exactText(message));
  }

  /**
   * Get the names of a list of Items in the specified the ranage.
   *
   * @param start The start index of the range.
   * @param end The end index of the range.
   */
  public String[] getItemNamesByRange(int start, int end) {
    return IntStream.range(start, end).mapToObj(this::getItemNameByIndex).toArray(String[]::new);
  }

  public String[] getTopNItemNames(int n) {
    return getItemNamesByRange(0, n);
  }

  /**
   * Get the name of an Item by its index in the search result list.
   *
   * @param index The position in which the target Item sits in the search result list.
   */
  public String getItemNameByIndex(int index) {
    List<WebElement> items =
        driver.findElements(By.xpath("//li[@aria-label='Search result list item']"));
    try {
      WebElement item = items.get(index);
      return item.findElement(By.tagName("a")).getText();
    } catch (IndexOutOfBoundsException e) {
      return "Unable to locate the target item";
    }
  }

  /**
   * Save a search to Favourite, returning once the save is confirmed so that a caller can safely
   * navigate away.
   *
   * @param name Name of the favourite search
   */
  public void addToFavouriteSearch(String name) {
    SelenideElement favouriteButton = $(ADD_SEARCH_TO_FAVOURITES_BUTTON);
    favouriteButton.click();

    SelenideElement favouriteDialog = $(dialogBy);
    SelenideElement nameInput = favouriteDialog.$(By.tagName("input"));
    nameInput.sendKeys(name);

    confirmDialog();
    verifySnackbarMessage(SAVE_SEARCH_CONFIRMATION);
  }

  /**
   * Add an item to favourites from the search results page using default settings.
   *
   * @param name The name of the item to add to favourites.
   */
  public void addItemToFavourites(String name) {
    addItemToFavourites(name, null, true);
  }

  /**
   * Add an item to favourites from the search results page with the specified tags.
   *
   * @param name The name of the item to add to favourites.
   * @param tags An array of tags to associate with the favourite item.
   */
  public void addItemToFavourites(String name, String[] tags) {
    addItemToFavourites(name, tags, true);
  }

  /**
   * Add an item to favourites from the search results page.
   *
   * @param itemName The name of the item to add to favourites.
   * @param tags An array of tags to associate with the favourite item.
   * @param useLatestVersion If true, the favourite will track the latest version of the item.
   */
  public void addItemToFavourites(String itemName, String[] tags, boolean useLatestVersion) {
    WebElement addToFavouritesButton =
        driver.findElement(favouriteButtonLocator(itemName, "Add to favourites"));
    addToFavouritesButton.click();

    // Wait for the dialog to appear.
    WebElement favouriteDialog = driver.findElement(dialogBy);

    // Enter each tag followed by the Enter key.
    Optional.ofNullable(tags)
        .ifPresent(
            ts -> {
              WebElement tagsInput =
                  favouriteDialog.findElement(By.xpath(".//input[@role='combobox']"));
              Arrays.stream(ts).forEach(tag -> tagsInput.sendKeys(tag, Keys.ENTER));
            });

    // Select version radio based on the `useLatestVersion` value
    String versionValue = useLatestVersion ? "latest" : "this";
    WebElement versionRadio =
        favouriteDialog.findElement(
            By.xpath(".//input[@type='radio' and @value='" + versionValue + "']"));
    if (!versionRadio.isSelected()) {
      versionRadio.click();
    }

    // Click the confirmation button.
    confirmDialog();

    waiter.until(
        ExpectedConditions.presenceOfElementLocated(
            favouriteButtonLocator(itemName, "Remove from favourites")));
  }

  /**
   * Unfavourite an item from the search results page.
   *
   * @param itemName The name of the item to remove from favourites.
   */
  public void removeFavouriteFromSearchResult(String itemName) {
    By favRemoveButtonLocator = favouriteButtonLocator(itemName, "Remove from favourites");
    WebElement removeButton = driver.findElement(favRemoveButtonLocator);
    waiter.until(ExpectedConditions.elementToBeClickable(removeButton));
    removeButton.click();
    confirmDialog();

    waiter.until(ExpectedConditions.numberOfElementsToBe(favRemoveButtonLocator, 0));
  }

  /**
   * Build a 'By' locator for the favourite button of a search result item.
   *
   * @param itemTitle The title of the item.
   * @param ariaLabel The aria-label of the button.
   * @return A By locator for the favourite button.
   */
  private By favouriteButtonLocator(String itemTitle, String ariaLabel) {
    return By.xpath(String.format(itemButtonXpath, itemTitle, ariaLabel));
  }

  /**
   * Open modify key resource dialog and select an item to add to key resource.
   *
   * @param itemName Name of the item.
   * @param hierarchyName Name of the hierarchy to add the item to.
   */
  public void addToKeyResource(String itemName, String hierarchyName) {
    By addToKeyResourceButtonXpath =
        By.xpath(
            "//div[h6[a[string(.)='"
                + itemName
                + "']]]//button[@aria-label='Add as key resource to a hierarchy']");

    WebElement addToKeyResourceButton = driver.findElement(addToKeyResourceButtonXpath);
    addToKeyResourceButton.click();

    // wait for the dialog to loading
    String hierarchyXPathString =
"""
//div[@aria-labelledby='modify-key-resource-dialog-title']//p[contains(text(), '%s')]/ancestor::div[2]
"""
            .formatted(hierarchyName);
    By hierarchyXpath = By.xpath(hierarchyXPathString);
    By plusButtonXpath = By.xpath(".//button[@aria-label='Add to hierarchy']");

    WebElement plusButton =
        waiter
            .until(ExpectedConditions.visibilityOfElementLocated(hierarchyXpath))
            .findElement(plusButtonXpath);
    plusButton.click();
  }

  /** Get the number of search results. */
  public int getResultCount() {
    By itemX = By.xpath("//li[@aria-label='Search result list item']");
    return driver.findElements(itemX).size();
  }

  /**
   * Get one Refine Search control by ID.
   *
   * @param id The ID of a Refine Search control, excluding its prefix.
   */
  protected SelenideElement getRefineControl(String id) {
    return $(By.id("RefineSearchPanel-" + id)).should(exist);
  }

  /**
   * Select and click a button from a button group.
   *
   * @param buttonGroup The button group which contains buttons.
   * @param buttonText The text of a button.
   */
  private void selectFromButtonGroup(WebElement buttonGroup, String buttonText) {
    WebElement button = buttonGroup.findElement(By.xpath(".//button[text()='" + buttonText + "']"));
    button.click();
  }

  // Starting with MUI v7, the Date Picker's TextField is no longer a single input element.
  // Instead, it is composed of one or more editable <span> elements, depending on the date format.
  // To input a value, the first span must be clicked before sending any keys.
  // Once the first part of the date has been set, the remaining keys will automatically populate
  // the subsequent span elements in sequence.
  private void setDatePickerValue(WebElement parent, String label, String value) {
    // Use '@data-sectionindex='0' to locate the first section, and then use '@inputmode='numeric'
    // to locate the editable span.
    WebElement firstSpan =
        parent.findElement(
            By.xpath(
                "//div[@aria-labelledby='"
                    + label
                    + "']//span[@data-sectionindex='0']//span[@inputmode='numeric']"));
    firstSpan.click();
    firstSpan.sendKeys(value);
  }

  /**
   * Returns all item thumbnail elements on the page.
   *
   * @return List of thumbnail elements with class "OEQThumb-thumbnail".
   */
  public List<WebElement> getAllItemThumbnails() {
    return driver.findElements(By.cssSelector(".OEQThumb-thumbnail"));
  }

  /**
   * Find a link by its title, waiting until it is visible.
   *
   * @param linkTitle The title of the link.
   */
  public WebElement findLink(String linkTitle) {
    By title = By.linkText(linkTitle);
    return waiter.until(ExpectedConditions.visibilityOfElementLocated(title));
  }

  /**
   * Click a link by its title.
   *
   * @param linkTitle The title of the link.
   */
  public void selectLink(String linkTitle) {
    $(By.linkText(linkTitle)).shouldBe(visible).click();
  }

  /**
   * Checks if the wildcard search toggle is visible.
   *
   * @return True if the wildcard toggle is visible, false otherwise.
   */
  public boolean hasWildcardToggle() {
    return isVisible(By.xpath("//span[text()='Wildcard search']"));
  }
}
