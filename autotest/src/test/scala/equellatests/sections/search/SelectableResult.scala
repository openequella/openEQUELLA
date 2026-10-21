package equellatests.sections.search

import com.codeborne.selenide.Selectors.byTagAndText
import com.codeborne.selenide.Selenide.$
import com.tle.webtests.framework.Interactions.scrollToCentreAndClick
import equellatests.browserpage.WaitingBrowserPage
import org.openqa.selenium.By
import org.openqa.selenium.support.ui.ExpectedConditions

trait SelectableResult extends WaitingBrowserPage {
  def select(): Unit = {
    scrollToCentreAndClick($(pageBy).$(byTagAndText("button", "Select")))
    waitFor(
      ExpectedConditions
        .presenceOfNestedElementLocatedBy(pageBy, By.xpath("./div[contains(@class, 'selected')]"))
    )
  }
}
