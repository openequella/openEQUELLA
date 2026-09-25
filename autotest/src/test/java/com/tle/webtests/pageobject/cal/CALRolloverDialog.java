package com.tle.webtests.pageobject.cal;

import com.tle.webtests.pageobject.AbstractPage;
import com.tle.webtests.pageobject.WaitingPageObject;
import com.tle.webtests.pageobject.generic.component.SelectCourseDialog;
import com.tle.webtests.pageobject.searching.BulkActionDialog;
import com.tle.webtests.pageobject.searching.BulkResultsPage;
import com.tle.webtests.pageobject.searching.BulkSection;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class CALRolloverDialog extends AbstractPage<CALRolloverDialog> {
  @FindBy(id = "bro_c")
  private WebElement courseDropDown;

  private final BulkActionDialog dialog;
  private final BulkSection bulk;

  @FindBy(id = "bro_rd")
  private WebElement rolloverDatesCheckbox;

  public CALRolloverDialog(BulkActionDialog dialog, BulkSection bulk) {
    super(dialog.getContext());
    mustBeVisible = false;
    this.dialog = dialog;
    this.bulk = bulk;
  }

  @Override
  protected WebElement findLoadedElement() {
    return courseDropDown;
  }

  public CALRolloverDialog selectCourse(String course) {
    WaitingPageObject<BulkActionDialog> updater = dialog.updateWaiter();
    SelectCourseDialog selectCourseDialog = new SelectCourseDialog(context, "bro_c");
    selectCourseDialog.searchSelectAndFinish(course, updater);
    return get();
  }

  /**
   * Runs the bulk operation and waits for the refreshed search results, so the result list is safe
   * to read as soon as this returns.
   *
   * @return whether the operation completed without reporting any errors
   */
  public boolean execute() {
    BulkResultsPage resultsPage = dialog.execute();
    resultsPage.waitForAll();
    boolean noErrors = resultsPage.noErrors();
    resultsPage.close(bulk.getResultsUpdateWaiter());
    return noErrors;
  }

  public void setRolloverDates(boolean rolloverDates) {
    if (rolloverDatesCheckbox.isSelected() ^ rolloverDates) {
      rolloverDatesCheckbox.click();
    }
  }
}
