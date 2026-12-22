package io.github.openequella.pages.advancedsearch;

import static com.codeborne.selenide.Condition.clickable;
import static com.codeborne.selenide.Condition.exactTextCaseSensitive;
import static com.codeborne.selenide.Condition.textCaseSensitive;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selectors.byRole;
import static com.codeborne.selenide.Selectors.byTagAndText;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static io.github.openequella.Locators.byAriaLabel;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import io.github.openequella.pages.search.NewSearchPage;
import java.util.List;
import java.util.Optional;
import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.WebElement;

public class NewAdvancedSearchPage extends NewSearchPage {

  public NewAdvancedSearchPage(PageContext context) {
    super(context);
  }

  public void selectAdvancedSearch(String name) {
    SelenideElement input = getAdvancedSearchInput();
    input.sendKeys(name);
    SelenideElement option = $$(byRole("option")).findBy(textCaseSensitive(name));
    option.click();
  }

  public String getSelection() {
    SelenideElement input = getAdvancedSearchInput();
    return input.getAttribute("value");
  }

  public void clearSelection() {
    SelenideElement selector = getAdvancedSearchSelector();
    // Click the input to display the Clear icon button.
    selector.$(By.tagName("input")).click();

    SelenideElement clearButton = selector.$(byAriaLabel("Clear"));
    clearButton.click();
  }

  /**
   * Wait until the title of a wizard control is displayed, such as one which scripting shows only
   * for some selections.
   *
   * @param title The title of the control.
   */
  public void verifyControlTitleDisplayed(String title) {
    $$("h6").findBy(exactTextCaseSensitive(title)).shouldBe(visible);
  }

  public WebElement getAdvancedSearchFilterIcon() {
    List<WebElement> buttons = driver.findElements(byAriaLabel("Show advanced search filters"));
    if (!buttons.isEmpty()) {
      return buttons.getFirst();
    }

    return null;
  }

  public WebElement getAdvancedSearchPanel() {
    List<WebElement> divs = driver.findElements(By.id("advanced-search-panel"));
    if (!divs.isEmpty()) {
      return divs.getFirst();
    }

    return null;
  }

  public void closeAdvancedSearchPanel() {
    WebElement panel = getAdvancedSearchPanel();
    if (panel != null) {
      WebElement closeButton = panel.findElement(byAriaLabel("Close"));
      closeButton.click();
    } else {
      throw new NoSuchElementException("Failed to find Advanced search panel");
    }
  }

  public void openAdvancedSearchPanel() {
    WebElement toggle = getAdvancedSearchFilterIcon();
    if (toggle != null) {
      toggle.click();
    } else {
      throw new NoSuchElementException("Failed to find Advanced search filter icon");
    }
  }

  public void search() {
    SelenideElement searchButton = $(byTagAndText("button", "Search"));
    searchButton.shouldBe(clickable).click();
  }

  public void updateEditBox(String query) {
    SelenideElement editbox = $(By.id("wiz-3-editbox"));
    editbox.sendKeys(query);
  }

  public void selectCheckbox(String value) {
    SelenideElement targetBox = $("input[type='checkbox'][value='" + value + "']");
    targetBox.click();
  }

  public void selectDateRange(String[] range) {
    Optional.ofNullable(range[0])
        .ifPresent(date -> $(By.id("wiz-0-calendar-start")).sendKeys(date));

    Optional.ofNullable(range[1]).ifPresent(date -> $(By.id("wiz-0-calendar-end")).sendKeys(date));
  }

  public void selectListbox(String value) {
    $(By.id("List Box-select")).click();
    SelenideElement targetOption = $$(byRole("option")).findBy(exactTextCaseSensitive(value));
    targetOption.click();
  }

  public void selectRadio(String value) {
    SelenideElement targetRadio = $("input[type='radio'][value='" + value + "']");
    targetRadio.click();
  }

  public void selectShuffleBox(String value) {
    SelenideElement shuffleBox = $(By.id("wiz-8-shufflebox-options"));
    SelenideElement targetOption = shuffleBox.$(byTagAndText("span", value));
    targetOption.click();

    $(byAriaLabel("Add selected")).click();
  }

  public void updateShuffleList(String query) {
    SelenideElement editbox = $(By.id("wiz-9-shufflelist-new-entry"));
    editbox.sendKeys(query);
    editbox.sendKeys(Keys.ENTER);
  }

  public void selectAutoTerm(String term) {
    SelenideElement autoTerm = $(By.id("wiz-10-termselector"));
    SelenideElement editbox = autoTerm.$(By.tagName("input"));
    editbox.sendKeys(term);
    editbox.sendKeys(Keys.DOWN);
    editbox.sendKeys(Keys.ENTER);
  }

  public void selectUser(String username) {
    SelenideElement userSelector = $(By.id("wiz-12-userselector"));

    // Open the dialog and search for the target user.
    userSelector.$(By.tagName("button")).click();
    SelenideElement dialog = $(dialogBy);
    SelenideElement input = dialog.$(By.tagName("input"));
    input.sendKeys(username);
    input.sendKeys(Keys.ENTER);

    // Select the target result.
    SelenideElement targetUser = dialog.$(byTagAndText("span", username));
    targetUser.shouldBe(clickable).click();

    // Confirm the selection.
    SelenideElement confirmButton = dialog.$(byTagAndText("button", "Select"));
    confirmButton.shouldBe(clickable).click();
  }

  private SelenideElement getAdvancedSearchSelector() {
    return getRefineControl("AdvancedSearchSelector");
  }

  private SelenideElement getAdvancedSearchInput() {
    return getAdvancedSearchSelector().$(By.tagName("input"));
  }
}
