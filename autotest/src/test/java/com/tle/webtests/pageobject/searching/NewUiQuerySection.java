package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.PageObject;
import com.tle.webtests.pageobject.WaitingPageObject;
import org.openqa.selenium.WebElement;

/**
 * The search bar of the New UI search page, for the legacy search page objects.
 *
 * <p>The New UI searches a typed query by itself, 500ms after the last key press, so {@link
 * #setQuery} and {@link #search(String, WaitingPageObject)} type the query and wait for that
 * search.
 */
public class NewUiQuerySection extends AbstractQuerySection<NewUiQuerySection> {
  private static final String SEARCH_BAR = "#searchBar";

  // The input shares the aria-label, so match the button element.
  private static final String SEARCH_BUTTON = "button[aria-label='Search']";

  public NewUiQuerySection(PageContext context) {
    super(context);
  }

  // Elements are looked up in methods, not held in fields, because AbstractPage's PageFactory
  // would replace any WebElement field with a plain Selenium proxy.
  private SelenideElement searchBar() {
    return $(SEARCH_BAR);
  }

  @Override
  protected WebElement findLoadedElement() {
    return searchBar().toWebElement();
  }

  @Override
  protected WebElement getSearchButton() {
    return $(SEARCH_BUTTON);
  }

  @Override
  public void setQuery(String query, boolean clear) {
    typeQuery(query);
    waiter.until(new NewUiItemListPage.SearchSettled());
  }

  // The caller's waiter catches the debounced search.
  @Override
  public <P extends PageObject> P search(String query, WaitingPageObject<P> resultsUpdate) {
    typeQuery(query);
    return resultsUpdate.get();
  }

  @Override
  public String getQueryText() {
    return searchBar().getValue();
  }

  private void typeQuery(String query) {
    clearText(searchBar());
    searchBar().sendKeys(query);
  }
}
