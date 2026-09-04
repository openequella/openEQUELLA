package equellatests

import com.tle.webtests.framework.{PageContext, TestConfig}
import com.tle.webtests.pageobject.LoginPage
import equellatests.TestChecker.withBrowserDriver
import equellatests.domain.TestLogon
import org.scalatest.Suite

/** For suites whose tests are each a self-contained browser session: opens a driver, logs on, runs
  * the body against the resulting context, then quits.
  */
trait SingleSessionBrowserTest { self: Suite =>

  def withLogon[A](logon: TestLogon)(f: PageContext => A): A = {
    val testConfig = new TestConfig(GlobalConfig.baseFolderForInst(logon.inst), false)
    withBrowserDriver(suiteName, testConfig) { driver =>
      val context = new PageContext(driver, testConfig, testConfig.getInstitutionUrl)
      new LoginPage(context).load().login(logon.username, logon.password)
      f(context)
    }
  }
}
