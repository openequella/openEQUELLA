package com.tle.webtests.framework;

import com.tle.webtests.pageobject.AbstractPage;
import org.openqa.selenium.By;

public final class EBy {

  private EBy() {
    throw new UnsupportedOperationException();
  }

  public static By buttonText(String text) {
    return By.xpath(
        ".//button[normalize-space(child::text()) = " + AbstractPage.quoteXPath(text) + "]");
  }

  public static By linkText(String text) {
    return By.xpath(".//a[normalize-space(child::text()) = " + AbstractPage.quoteXPath(text) + "]");
  }

  /**
   * Finds an element labelled by the element with the given text through aria-labelledby, such as a
   * MUI select. XPath is only used to follow that link from the label to the element.
   */
  public static By ariaLabelledBy(String labelText) {
    return By.xpath(
        "//*[@aria-labelledby = //*[normalize-space() = "
            + AbstractPage.quoteXPath(labelText)
            + "]/@id]");
  }
}
