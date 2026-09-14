package com.tle.webtests.pageobject.generic.component;

import static com.codeborne.selenide.Selenide.$;
import static com.tle.webtests.framework.Interactions.scrollToCentreAndClick;
import static com.tle.webtests.framework.Interactions.scrollToCentreAndClickX;

import com.codeborne.selenide.ElementsCollection;
import com.tle.common.Utils;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.AbstractPage;
import java.util.List;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebElement;

public class EquellaSelect extends AbstractPage<EquellaSelect> {
  private final WebElement origSelect;

  /**
   * The widget's elements are located afresh on every use rather than cached when the page loads.
   * Holding them in fields meant that anything re-rendering the wizard between construction and use
   * left this object operating on detached nodes, which surfaced as a stale element reference from
   * whichever method happened to run next.
   */
  private final String selectId;

  public EquellaSelect(PageContext context, WebElement select) {
    super(context, By.xpath("following-sibling::div[contains(@class, 'newListSelected')]"));
    origSelect = select;
    selectId = select.getAttribute("id");
    setRelativeTo(origSelect);
    get();
  }

  private By dropDivBy() {
    return By.xpath(
        "id("
            + quoteXPath(selectId)
            + ")/following-sibling::div[contains(@class,"
            + " 'newListSelected')]");
  }

  private By textDivBy() {
    return By.xpath(
        "id("
            + quoteXPath(selectId)
            + ")/following-sibling::div[contains(@class,"
            + " 'newListSelected')]/div[@class='selectedTxt']");
  }

  public void selectByVisibleText(String name) {
    scrollToCentreAndClick(textDivBy());
    scrollToCentreAndClickX(
        "id("
            + quoteXPath(selectId)
            + ")/following-sibling::div[1]//a[text()="
            + quoteXPath(name)
            + "]");
  }

  public void selectByValue(String value) {
    WebElement option =
        origSelect.findElement(By.xpath(".//option[@value=" + quoteXPath(value) + "]"));
    String text =
        (String)
            ((JavascriptExecutor) driver).executeScript("return arguments[0].innerHTML;", option);
    text = Utils.unent(text);
    selectByVisibleText(text);
  }

  /**
   * Weird behavior in the xpath: if the int parameter is 0, the resultant xpath ".//a[1]" acts as
   * expected, but for any other value, the integer value must be quoted, to wit: ".//a['7']" or
   * ".//a[position()='7']". An alternative to that lunacy is to retrieve the WebElements as a list,
   * and then (having established list size lies within parameter size) use the list.get(n) accessor
   * to click the targeted element. Selenium bug?
   *
   * @param index
   */
  public void selectByIndex(int index) {
    $(textDivBy()).click();
    ElementsCollection options = $(dropDivBy()).$$x(".//a");
    if (options.size() <= index) {
      throw new NoSuchElementException(
          "Select " + selectId + " has " + options.size() + " options; no option at " + index);
    }
    options.get(index).click();
  }

  public List<WebElement> getOptionElements() {
    return origSelect.findElements(By.xpath(".//option"));
  }

  public String getSelectedValue() {
    List<WebElement> options = getOptionElements();
    String value = null;
    for (WebElement opt : options) {
      if (opt.isSelected()) {
        value = opt.getAttribute("value");
        break;
      }
    }
    return value;
  }

  public List<WebElement> getSelectableHyperinks() {
    // first click opens the list
    $(textDivBy()).click();
    String theXpath = "id(" + quoteXPath(selectId) + ")/..//a";
    List<WebElement> foundElements = driver.findElements(By.xpath(theXpath));
    // we may need to click again to close the list, but can't do it yet
    return foundElements;
  }

  public String getSelectedText() {
    return $(textDivBy()).getText();
  }

  public void clickOn() {
    $(textDivBy()).click();
  }

  public boolean isDisabled() {
    return !origSelect.isEnabled();
  }
}
