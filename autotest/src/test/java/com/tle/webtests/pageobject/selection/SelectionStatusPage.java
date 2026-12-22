package com.tle.webtests.pageobject.selection;

import static com.tle.webtests.framework.Interactions.scrollToCentreAndClick;

import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.AbstractPage;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public class SelectionStatusPage extends AbstractPage<SelectionStatusPage> {
  private static final By FINISHED_BUTTON = By.id("ss_finishedButton");

  public SelectionStatusPage(PageContext context) {
    super(context);
  }

  @Override
  protected WebElement findLoadedElement() {
    return driver.findElement(FINISHED_BUTTON);
  }

  public SelectionCheckoutPage finishSelections() {
    scrollToCentreAndClick(FINISHED_BUTTON);
    return new SelectionCheckoutPage(context).get();
  }
}
