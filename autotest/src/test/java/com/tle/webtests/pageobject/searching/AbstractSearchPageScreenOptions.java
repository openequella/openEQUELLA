package com.tle.webtests.pageobject.searching;

import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.generic.component.EquellaSelect;
import com.tle.webtests.pageobject.generic.page.AbstractScreenOptions;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public abstract class AbstractSearchPageScreenOptions<T extends AbstractSearchPageScreenOptions<T>>
    extends AbstractScreenOptions<T> {

  private EquellaSelect perPageList;

  public AbstractSearchPageScreenOptions(PageContext context) {
    super(context);
  }

  @Override
  public void checkLoaded() throws Error {
    super.checkLoaded();
    WebElement perPageElem = driver.findElement(By.id("p_pp"));
    perPageList = new EquellaSelect(context, perPageElem);
  }

  /**
   * Selects the number-of-results-per-page option and closes screen options in the New UI.
   *
   * @param perPage option value: {@code min}, {@code middle}, or {@code max}
   */
  public void setPerPage(String perPage) {
    perPageList.selectByValue(perPage);
    if (isNewUI()) {
      close();
    }
  }

  /**
   * Parses the selected per-page option value as an integer.
   *
   * @return the numeric value of the selected option
   */
  public int getPerPage() {
    return Integer.parseInt(perPageList.getSelectedValue());
  }
}
