package com.tle.webtests.pageobject.settings;

import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.AbstractPage;
import com.tle.webtests.pageobject.ReceiptPage;
import com.tle.webtests.pageobject.WaitingPageObject;
import com.tle.webtests.pageobject.generic.component.Calendar;
import java.util.Date;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;

public class CourseDefaultsPage extends AbstractPage<CourseDefaultsPage> {
  public static String START_PREFIX_ID = "_sdt"; // full id is _sdtvis
  public static String END_PREFIX_ID = "_edt"; // full id is _edtvis
  public static final String COURSE_DEFAULTS_SETTINGS_SECTION_TITLE = "Course defaults";
  private static final String SAVE_RECEIPT = "Course settings saved successfully";

  @FindBy(id = "_saveButton")
  private WebElement save;

  public CourseDefaultsPage(PageContext context) {
    super(
        context,
        By.xpath("//h2[text()=" + quoteXPath(COURSE_DEFAULTS_SETTINGS_SECTION_TITLE) + ']'));
  }

  public Calendar getStartDate(PageContext context) {
    return new Calendar(context, START_PREFIX_ID).get();
  }

  public Calendar getEndDate(PageContext context) {
    return new Calendar(context, END_PREFIX_ID).get();
  }

  /**
   * Saves the settings and waits for the save to be confirmed.
   *
   * <p>The heading this page loads on survives the reload, so the receipt is the only thing that
   * distinguishes a save that landed from one that merely started.
   */
  public CourseDefaultsPage save() {
    WaitingPageObject<CourseDefaultsPage> saved = ReceiptPage.waiter(SAVE_RECEIPT, this);
    save.click();
    return saved.get();
  }

  public void setStartDate(java.util.Calendar date) {
    getStartDate(context).setDate(date, this);
  }

  public void setEndDate(java.util.Calendar date) {
    getEndDate(context).setDate(date, this);
  }

  public Date getStartDate() {
    return getStartDate(context).getHiddenDateValue();
  }

  public Date getEndDate() {
    return getEndDate(context).getHiddenDateValue();
  }
}
