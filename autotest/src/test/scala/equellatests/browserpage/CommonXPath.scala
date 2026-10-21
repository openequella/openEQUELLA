package equellatests.browserpage

import org.openqa.selenium.By

object CommonXPath {

  def buttonWithText(t: String): By =
    By.xpath(s".//button[normalize-space(text()) = ${BrowserPage.quoteXPath(t)}]")

  def pageTitle(title: String): By =
    By.xpath(
      "//header/div/div/h5[text()=" + BrowserPage.quoteXPath(title) + "]"
    )
}
