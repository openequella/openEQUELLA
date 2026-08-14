package com.tle.webtests.pageobject;

import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.ExpectedConditions;

public final class ReceiptPage {

  private ReceiptPage() {
    throw new UnsupportedOperationException();
  }

  private static final By BY_RECEIPT = By.xpath("//div[@id='receipt-message']/span");

  public static <T extends PageObject> WaitingPageObject<T> waiter(
      String text, WaitingPageObject<T> pageObject) {
    return ExpectWaiter.waiter(condition(text), pageObject);
  }

  public static <T extends PageObject> WaitingPageObject<T> waiterContains(
      String text, WaitingPageObject<T> pageObject) {
    return ExpectWaiter.waiter(containsCondition(text), pageObject);
  }

  public static ExpectedCondition<?> condition(String text) {
    return ExpectedConditions2.textToEqualInElement(null, BY_RECEIPT, text);
  }

  public static ExpectedCondition<?> containsCondition(String text) {
    return ExpectedConditions.textToBePresentInElementLocated(BY_RECEIPT, text);
  }
}
