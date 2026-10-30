package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Selenide.$;
import static com.tle.webtests.framework.Interactions.scrollToCentreAndClick;

import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;
import org.openqa.selenium.SearchContext;

/** A search result on the New UI search page, for the legacy search page objects. */
public class NewUiItemSearchResult extends ItemSearchResult {
  // The button that selects a result in a selection session, shown on each live result.
  static final String SELECT_SUMMARY_PAGE_BUTTON = "button[aria-label='Select summary page']";

  // The count of selected resources in a selection session's selection summary.
  private static final String SELECTED_RESOURCES_COUNT = "#selection-summary h4";

  public NewUiItemSearchResult(AbstractResultList<?, ?> page, SearchContext relativeTo, By by) {
    super(page, relativeTo, by);
  }

  private SelenideElement titleLink() {
    return $(resultDiv).$("h6 a");
  }

  @Override
  public void clickTitle() {
    scrollToCentreAndClick(titleLink());
  }

  @Override
  public String getTitle() {
    return titleLink().getText();
  }

  /**
   * Selects or unselects this result, as the legacy result's buttons did.
   *
   * <p>The New UI only supports selecting a result in a selection session, with its "Select summary
   * page" button. It has no plain "Select" button on a result, and no way to unselect one from the
   * results.
   *
   * @param checked true to select the result, false to unselect it
   * @param selection true to use the "Select summary page" button of a selection session, false to
   *     use a plain "Select" button
   * @throws UnsupportedOperationException when either flag is {@code false}
   */
  @Override
  public void setChecked(boolean checked, boolean selection) {
    checkSelectionSupported(checked, selection);

    String countBefore = selectedResourcesCount().getText();
    clickSelectSummaryPageButton();
    waitForSelectedResourcesCountToChange(countBefore);
  }

  private static void checkSelectionSupported(boolean checked, boolean selection) {
    if (!checked || !selection) {
      throw new UnsupportedOperationException(
          "Only selecting a result with its 'Select summary page' button is supported on the"
              + " New UI search page");
    }
  }

  private static SelenideElement selectedResourcesCount() {
    return $(SELECTED_RESOURCES_COUNT);
  }

  private void clickSelectSummaryPageButton() {
    $(resultDiv).$(SELECT_SUMMARY_PAGE_BUTTON).click();
  }

  // A change in the count of selected resources in the page's selection summary shows the
  // selection has been made.
  private static void waitForSelectedResourcesCountToChange(String countBefore) {
    selectedResourcesCount().shouldNotHave(exactText(countBefore));
  }

  // The status is the first entry in the result's metadata row, such as "Live" or "Moderating".
  @Override
  public String getStatus() {
    return $(resultDiv).$(".SearchResult-status").getText().trim().toLowerCase();
  }
}
