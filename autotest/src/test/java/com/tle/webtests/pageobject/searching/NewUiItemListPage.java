package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Selectors.withText;
import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.ExpectWaiter;
import com.tle.webtests.pageobject.WaitingPageObject;
import java.time.Duration;
import java.time.Instant;
import org.openqa.selenium.By;
import org.openqa.selenium.SearchContext;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedCondition;

/** The search result list of the New UI search page, for the legacy search page objects. */
public class NewUiItemListPage extends ItemListPage {
  private static final String RESULT_ITEM = "li[aria-label='Search result list item']";
  private static final String SPINNER = "span[aria-label='Loading search results...']";
  static final String SEARCH_RESULT_LIST = "ul[data-testid='search-result-list']";

  // How long to wait for a search to start, which the spinner appearing shows, before deciding
  // that it has already finished or that no search was started. It only bounds the wait for the
  // start: once the spinner is seen, the wait lasts until the spinner goes. It must cover the 500ms
  // debounce between typing a query and its search starting.
  private static final Duration SEARCH_START_TIMEOUT = Duration.ofSeconds(2);

  public NewUiItemListPage(PageContext context) {
    super(context);
  }

  @Override
  public WebElement getResultsDiv() {
    return $(SEARCH_RESULT_LIST).toWebElement();
  }

  @Override
  public WaitingPageObject<ItemListPage> getUpdateWaiter() {
    return ExpectWaiter.waiter(new SearchSettled(), this);
  }

  // In a selection session the title link is wrapped together with the result's select button, so
  // it is not a direct child of the title heading.
  @Override
  protected String getXPathForTitle(String title) {
    return "//li[.//h6//a[normalize-space()=" + quoteXPath(normaliseSpace(title)) + "]]";
  }

  // Each result item is wrapped in its own div, so it is the wrapper that is counted.
  @Override
  protected By getByForResult(int index) {
    return By.cssSelector("div:nth-of-type(" + index + ") > " + RESULT_ITEM);
  }

  @Override
  protected By getResultItemBy() {
    return By.cssSelector(RESULT_ITEM);
  }

  @Override
  public boolean isResultsAvailable() {
    SelenideElement resultList = $(SEARCH_RESULT_LIST).should(exist);
    $(SPINNER).shouldNot(exist);
    return resultList.$(RESULT_ITEM).exists();
  }

  // The total is in the result list's header, "Search results (<count>)".
  @Override
  public int getTotalAvailable() {
    SelenideElement total = $(withText("Search results ("));
    return total.exists() ? parseAllAvailableFromSummaryString(total.getText()) : 0;
  }

  @Override
  protected ItemSearchResult createResult(SearchContext searchContext, By by) {
    return new NewUiItemSearchResult(this, searchContext, by);
  }

  // Whether the search started by an action has settled, so its results are ready to read. A search
  // shows a spinner while it runs, so the wait normally ends once the spinner has been seen and has
  // gone. The spinner may never be seen, though: the search can start and finish between two
  // checks, or the action may not start a search at all. Either way there is nothing left to wait
  // for, so the wait also ends if the spinner has not been seen within SEARCH_START_TIMEOUT.
  static final class SearchSettled implements ExpectedCondition<Boolean> {
    // Set at the first check, not when the condition is created: a waiter is created before the
    // action that starts the search, and the action's own time must not count towards
    // SEARCH_START_TIMEOUT.
    private Instant waitStartedAt;
    private boolean spinnerSeen;

    @Override
    public Boolean apply(WebDriver driver) {
      if (waitStartedAt == null) {
        waitStartedAt = Instant.now();
      }
      boolean spinnerShowing = !driver.findElements(By.cssSelector(SPINNER)).isEmpty();
      spinnerSeen |= spinnerShowing;

      // A search has settled when both:
      // 1. The spinner is not shown;
      // 2. The spinner was seen, or it has not been seen within SEARCH_START_TIMEOUT.
      return !spinnerShowing && (spinnerSeen || startTimedOut());
    }

    private boolean startTimedOut() {
      return Duration.between(waitStartedAt, Instant.now()).compareTo(SEARCH_START_TIMEOUT) > 0;
    }
  }
}
