package com.tle.webtests.pageobject.searching;

import static com.codeborne.selenide.Selenide.$;
import static com.tle.webtests.framework.Interactions.scrollToCentreAndClick;

import com.codeborne.selenide.SelenideElement;
import org.openqa.selenium.By;
import org.openqa.selenium.SearchContext;

/** A search result on the New UI search page, for the legacy search page objects. */
public class NewUiItemSearchResult extends ItemSearchResult {
  // The button that selects a result in a selection session, shown on each live result.
  static final String SELECT_SUMMARY_PAGE_BUTTON = "button[aria-label='Select summary page']";

  public NewUiItemSearchResult(AbstractResultList<?, ?> page, SearchContext relativeTo, By by) {
    super(page, relativeTo, by);
  }

  private SelenideElement titleLink() {
    return $(resultDiv).$("h6 a");
  }

  @Override
  public void clickTitle() {
    scrollToCentreAndClick(titleLink());
  }

  @Override
  public String getTitle() {
    return titleLink().getText();
  }

  // The status is the first entry in the result's metadata row, such as "Live" or "Moderating".
  @Override
  public String getStatus() {
    return $(resultDiv).$(".SearchResult-status").getText().trim().toLowerCase();
  }
}
