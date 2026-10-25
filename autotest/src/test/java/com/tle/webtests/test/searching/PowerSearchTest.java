package com.tle.webtests.test.searching;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import com.tle.webtests.framework.TestInstitution;
import com.tle.webtests.pageobject.searching.ItemListPage;
import com.tle.webtests.pageobject.searching.PowerSearchPage;
import com.tle.webtests.pageobject.searching.SearchPage;
import com.tle.webtests.pageobject.wizard.controls.CalendarControl;
import com.tle.webtests.test.AbstractCleanupAutoTest;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.TimeZone;
import org.testng.annotations.Test;

@TestInstitution("fiveo")
public class PowerSearchTest extends AbstractCleanupAutoTest {
  public static final String FIRST = "PowerSearchTest - Single Selections";
  public static final String SECOND = "PowerSearchTest - Second Single";
  public static final String MULTIPLE = "PowerSearchTest - Multiple Selections";

  @Override
  protected void cleanupAfterClass() throws Exception {
    // dont clean anything
  }

  // Disabled until OEQ-3159: AdvancedSearchPageTest only covers the first calendar control,
  // and the legacy power search page is gone.
  @Test(enabled = false)
  public void dates() throws Exception {
    DateFormat dfm = new SimpleDateFormat("yyyy-MM-dd");
    dfm.setTimeZone(TimeZone.getTimeZone("Etc/UTC"));

    PowerSearchPage power = power();
    CalendarControl range = power.calendar(1);
    range.setDateRange(dfm.parse("2011-04-20"), dfm.parse("2011-04-29"));
    power.search();
    assertResults(FIRST, SECOND);

    power = power();
    range = power.calendar(1);
    range.setDateRange(dfm.parse("2011-04-29"), dfm.parse("2011-04-29"));
    power.search();
    assertResults(SECOND);

    power = power();
    range = power.calendar(1);
    range.setDateRange(dfm.parse("2011-04-01"), dfm.parse("2011-04-01"));
    power.search();
    assertResults();

    power = power();
    range = power.calendar(2);
    range.setDateRange(dfm.parse("2011-04-01"), dfm.parse("2011-04-10"));
    power.search();
    assertResults(FIRST);

    power = power();
    range = power.calendar(2);
    range.setDateRange(dfm.parse("2011-04-01"), dfm.parse("2011-04-01"));
    power.search();
    assertResults(FIRST);

    power = power();
    range = power.calendar(2);
    range.setDateRange(dfm.parse("2011-04-10"), dfm.parse("2011-04-10"));
    power.search();
    assertResults(FIRST);

    power = power();
    range = power.calendar(2);
    range.setDate(dfm.parse("2011-04-11"));
    power.search();
    assertResults();

    power = power();
    range = power.calendar(2);
    range.setEndDate(dfm.parse("2011-05-11"));
    power.search();
    assertResults(FIRST);
  }

  // Disabled until OEQ-3159: the legacy power search page is gone, and AdvancedSearchPageTest
  // does not yet cover editing and clearing a search.
  @Test(enabled = false)
  public void editAndClear() {
    PowerSearchPage power = power();
    power.editbox(4, "An Edit box");
    SearchPage search = power.search();
    assertResults(FIRST);

    // Edit query and ensure value is the same
    power = search.editQuery();
    assertEquals(power.editbox(4).getText(), "An Edit box");

    // Change it to something else and ensure the results change
    power.editbox(4, "Something else");
    search = power.search();
    assertResults(SECOND);

    // Clear the query and ensure the results are now for everything
    search = search.clearQuery();
    assertResults(FIRST, SECOND, MULTIPLE);

    // Edit again to ensure the control is now empty
    power = search.editQuery();
    assertEquals(power.editbox(4).getText(), "");

    // And again make sure the results are for everything
    power.search();
    assertResults(FIRST, SECOND, MULTIPLE);
  }

  private void assertResults(String... titles) {
    ItemListPage results = new SearchPage(context).results();
    assertEquals(results.getResults().size(), titles.length, "Wrong number of results");

    for (String title : titles) {
      assertTrue(results.doesResultExist(title, 1), "Item '" + title + "' not found");
    }
  }

  private PowerSearchPage power() {
    SearchPage search = new SearchPage(context).load();
    return search.setWithinPowerSearch("All Controls Power Search");
  }
}
