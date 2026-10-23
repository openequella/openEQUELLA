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
 * <p>The New UI searches a typed query by itself, 500ms after the last key press (a debounce).
 * Pressing Enter does nothing, and until the debounced search starts, the Search button still
 * searches with the previous query. Clicking it after typing would search the previous query and
 * then the typed one, so a typed query is left to its debounced search, and the button is only
 * clicked to re-run an unchanged query.
 *
 * <p>{@link #debouncedSearchPending} records that a typed query's search is still due. {@link
 * #setQuery} sets it, and the next of {@link #search} or {@link #applyPendingQuery} waits for that
 * search and clears it.
 */
public class NewUiQuerySection extends AbstractQuerySection<NewUiQuerySection> {
  private static final String SEARCH_BAR = "#searchBar";

  // The input shares the aria-label, so match the button element.
  private static final String SEARCH_BUTTON = "button[aria-label='Search']";

  // Whether a typed query's debounced search is still due, and so not yet waited for.
  private boolean debouncedSearchPending;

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

  // Unlike the legacy search bar, Escape is not pressed afterwards: in the New UI it clears the
  // query.
  @Override
  public void setQuery(String query, boolean clear) {
    clearText(searchBar());
    searchBar().sendKeys(query);
    debouncedSearchPending = true;
  }

  /**
   * Waits for a typed query's debounced search, if it is still due, so that the query has been
   * searched before a filter changes.
   *
   * <p>The debounced search uses the search options from when the query was typed. If a filter
   * changed before it ran, it would run afterwards with the old options and undo the change. {@link
   * SearchPage} calls this before every action that starts a search.
   *
   * <p>If the debounced search has already run by the time this is called, the wait sees no spinner
   * and only ends after the result list's search start timeout.
   */
  void applyPendingQuery() {
    if (debouncedSearchPending) {
      waiter.until(new NewUiItemListPage.SearchSettled());
      debouncedSearchPending = false;
    }
  }

  // A typed query is searched by its debounced search, so the button only re-runs an unchanged one.
  @Override
  public <P extends PageObject> P search(WaitingPageObject<P> resultsUpdate) {
    if (!debouncedSearchPending) {
      getSearchButton().click();
    }
    debouncedSearchPending = false;
    return resultsUpdate.get();
  }

  @Override
  public String getQueryText() {
    return searchBar().getValue();
  }
}
