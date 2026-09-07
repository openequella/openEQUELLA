package equellatests

import com.tle.webtests.framework.{PageContext, TestConfig}
import com.tle.webtests.pageobject.LoginPage
import equellatests.TestChecker.{screenshotName, withBrowserDriver}
import equellatests.domain.TestLogon
import org.scalactic.source.Position
import org.scalatest.funsuite.AnyFunSuiteLike

/** For suites whose tests are each a self-contained browser session: opens a driver, logs on, runs
  * the body against the resulting context, then quits.
  */
trait SingleSessionBrowserTest { self: AnyFunSuiteLike =>

  /** Registers a ScalaTest test that runs `f` against a browser logged on as `logon`, closing the
    * browser afterwards. `name` names both the test and any failure screenshot.
    *
    * `pos` is forwarded rather than left to be filled in here, so that the test's registered
    * location - what IntelliJ jumps to, and what any reporter reading `Location` shows - is the
    * suite's own call to this method rather than this line. It does not affect stack traces.
    */
  def browserTest(name: String)(logon: TestLogon)(f: PageContext => Any)(implicit
      pos: Position
  ): Unit =
    test(name) {
      val testConfig = new TestConfig(GlobalConfig.baseFolderForInst(logon.inst), false)
      withBrowserDriver(screenshotName(suiteName, name), testConfig) { driver =>
        val context = new PageContext(driver, testConfig, testConfig.getInstitutionUrl)
        new LoginPage(context).load().login(logon.username, logon.password)
        f(context)
      }
    }(pos)
}
