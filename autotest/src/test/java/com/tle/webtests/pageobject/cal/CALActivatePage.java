package com.tle.webtests.pageobject.cal;

import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.AbstractPage;
import com.tle.webtests.pageobject.WaitingPageObject;
import com.tle.webtests.pageobject.generic.component.Calendar;
import com.tle.webtests.pageobject.generic.component.EquellaSelect;
import com.tle.webtests.pageobject.generic.component.SelectCourseDialog;
import org.openqa.selenium.By;
import org.openqa.selenium.NotFoundException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class CALActivatePage<T extends AbstractPage<T>> extends AbstractPage<CALActivatePage<T>> {
  // Scoped to the error div: the mandatory class is also on every required field's asterisk.
  private static final By DATE_ERROR = By.cssSelector("#errorajax .mandatory");
  private static final String INVALID_RANGE = "'From' date must come before 'until'.";

  @FindBy(id = "cala_activateButton")
  private WebElement activateButton;

  @FindBy(id = "cala_cancelButton")
  private WebElement cancelButton;

  @FindBy(id = "cala_c")
  private WebElement citationElem;

  private Calendar fromDate;
  private Calendar untilDate;
  private final T from;
  private EquellaSelect citation;

  public CALActivatePage(PageContext context, T from) {
    super(context, By.id("cala_activateButton"));
    this.from = from;
  }

  @Override
  public void checkLoaded() throws Error {
    super.checkLoaded();
    fromDate = new Calendar(context, "cala_fd").get();
    untilDate = new Calendar(context, "cala_ud").get();
    citation = new EquellaSelect(context, citationElem).get();
  }

  public CALViolationPage activateExpectingViolation() {
    activateButton.click();
    return new CALViolationPage(context).get();
  }

  public T activate() {
    activateButton.click();
    return from.get();
  }

  public void setDates(java.util.Calendar[] range) {
    fromDate.setDate(range[0], this);
    untilDate.setDate(range[1], this);
  }

  public void setDatesHidden(java.util.Calendar[] range) {
    fromDate.setDateHidden(range[0].getTime());
    untilDate.setDateHidden(range[1].getTime());
  }

  /**
   * Clicks activate and waits for this page to come back, which is what happens when the request
   * fails validation. Whether it did is the caller's to assert.
   *
   * <p>The activate button exists on the page being left as well as the one arriving, so waiting
   * for the old one to go stale is the only reliable signal that the reload has happened.
   */
  public CALActivatePage<T> activateAndWaitForReload() {
    WaitingPageObject<CALActivatePage<T>> reloaded = updateWaiter();
    activateButton.click();
    return reloaded.get();
  }

  public CALOverridePage activateExpectingOverride() {
    activateButton.click();
    return new CALOverridePage(context, (CALSummaryPage) from).get();
  }

  public boolean isDateError() {
    try {
      return driver.findElement(DATE_ERROR).getText().contains(INVALID_RANGE);
    } catch (NotFoundException nfe) {
      return false;
    }
  }

  public boolean isViolation() {
    return new CALViolationPage(context).isLoaded();
  }

  public T okViolation() {
    return new CALViolationPage(context).get().okViolation(from);
  }

  public void setCourse(String courseName) {
    SelectCourseDialog scd = new SelectCourseDialog(context, "cala_course").get();
    scd.searchSelectAndFinish(courseName, this);
    // Wait for element text??
  }

  public Calendar getFromDate() {
    return fromDate;
  }

  public T cancel(WaitingPageObject<T> backTo) {
    cancelButton.click();
    return backTo.get();
  }

  public Calendar getUntilDate() {
    return untilDate;
  }

  public boolean containsCourseSelection() {
    return isPresent(By.xpath("//select[@id='calact_cs']"));
  }

  public void setCitation(String citationName) {
    citation.selectByVisibleText(citationName);
  }
}
