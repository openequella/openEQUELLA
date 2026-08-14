package com.tle.webtests.pageobject.wizard.controls;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$$;

import com.codeborne.selenide.ElementsCollection;
import com.tle.webtests.pageobject.AbstractPage;
import org.openqa.selenium.By;
import org.openqa.selenium.NotFoundException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;

public class AutoCompleteTermResults extends AbstractPage<AutoCompleteTermResults> {
  private WebElement rootUl;
  private AutoCompleteTermControl control;

  public AutoCompleteTermResults(AutoCompleteTermControl control) {
    super(control.getContext());
    this.control = control;
  }

  @Override
  protected WebElement findLoadedElement() {
    ElementsCollection openMenus = $$("ul.ui-autocomplete").filter(visible);
    if (openMenus.isEmpty()) {
      throw new NotFoundException("Autocomplete result list is not open yet");
    }
    rootUl = openMenus.first().toWebElement();
    return rootUl;
  }

  public AutoCompleteTermControl selectByIndex(int number) {
    WebElement listElem = waitForElement(rootUl, By.xpath("li[" + number + "]"));
    waiter.until(ExpectedConditions.elementToBeClickable(listElem));
    scrollToElement(listElem);
    forceButtonClickWithJS(listElem);
    return control.get();
  }
}
