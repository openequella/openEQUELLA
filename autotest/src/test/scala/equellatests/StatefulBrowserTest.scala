package equellatests

import java.util.UUID

import com.tle.webtests.framework.{PageContext, ScreenshotTaker, TestConfig}
import equellatests.browserpage.BrowserPage
import equellatests.domain._
import equellatests.pages.LoginPage
import org.scalacheck.Prop._
import org.scalacheck.{Gen, Prop}
import org.scalactic.source.Position

import scala.util.Try

trait SeleniumBrowser {
  var page: BrowserPage

  def createUnique: String = UUID.randomUUID().toString.filterNot(_ == '-')

  var unique: String = createUnique

  def resetUnique(): Unit = unique = createUnique

  def uniquePrefix(s: String) = s"$unique $s"

  def allUniqueQuery = s"+$unique"

  def uniqueQuery(n: String) = s"""+$unique "$n""""

  def run(action: => BrowserPage): Prop = withTry(Try(action).map((_, Prop.proved)))

  def runOnPage(action: PartialFunction[BrowserPage, BrowserPage]): Prop =
    verifyOnPage(action.andThen((_, Prop.proved)))

  def withTry(tried: Try[(BrowserPage, Prop)]): Prop =
    tried.fold(
      t => Prop.exception(t),
      { p =>
        page = p._1; p._2
      }
    )

  def verify(action: => (BrowserPage, Prop)): Prop = withTry(Try(action))

  def verifyOnPage(action: PartialFunction[BrowserPage, (BrowserPage, Prop)]): Prop =
    withTry(Try(action.applyOrElse(page, SimpleSeleniumBrowser.wrongState)))

  def verifyOnPageAndState[S](
      s: S
  )(action: PartialFunction[(S, BrowserPage), (BrowserPage, Prop)]): Prop =
    withTry(
      Try(
        action.applyOrElse(
          s -> page,
          (p: (S, BrowserPage)) => p._2 -> SimpleSeleniumBrowser.wrongPageProp
        )
      )
    )
}

object SimpleSeleniumBrowser {
  val wrongPageProp = Prop.falsified.label("Expected to be on a different page")
  val wrongState: BrowserPage => (BrowserPage, Prop) =
    _ -> wrongPageProp
}

case class SimpleSeleniumBrowser(var page: BrowserPage) extends SeleniumBrowser

trait LogonTestCase {
  def logon: TestLogon

  type Browser <: SeleniumBrowser

  def createInital: BrowserPage => Browser

  // The browser outlives this method, so it takes the open/close pair rather than
  // TestChecker.withBrowserDriver's loan pattern. destroyBrowser is the matching half.
  def createBrowser: Browser = {
    val testConfig = new TestConfig(GlobalConfig.baseFolderForInst(logon.inst), false)
    TestChecker.openBrowserDriver("opening", testConfig) { driver =>
      val context = new PageContext(driver, testConfig, testConfig.getInstitutionUrl)
      createInital(LoginPage(context).load().login(logon.username, logon.password))
    }
  }

  def destroyBrowser(): Unit = TestChecker.closeBrowserDriver()

}

trait SimpleTestCase extends LogonTestCase {
  type Browser = SimpleSeleniumBrowser
  override def createInital: BrowserPage => Browser = SimpleSeleniumBrowser.apply
}

/** State-machine harness for the property-based browser suites. Generates a sequence of `Command`s
  * from the current `State`, then replays them against a live browser, failing the property at the
  * first command whose in-browser verification does not hold.
  *
  * Mix into a [[PropertyBasedBrowserTest]] and register each scenario with [[statefulTest]]. Use
  * [[statefulProp]] directly only when the resulting `Prop` needs combining before being checked.
  */
trait StatefulBrowserTest { self: PropertyBasedBrowserTest =>
  type Command
  type Browser <: SeleniumBrowser
  type State

  def initialState: State

  def createBrowser: Browser

  /** Closes the browser [[createBrowser]] opened. Takes no argument because Selenide tracks the
    * driver per thread, so this must run on the thread that created it.
    */
  def destroyBrowser(): Unit

  def runCommand(c: Command, s: State): State

  def runCommandInBrowser(c: Command, s: State, b: Browser): Prop

  def executeProp(shortName: String, allCommands: Seq[Command]): Prop = {
    val b = createBrowser

    def nextCommand(s: State, commands: List[Command]): Prop =
      commands match {
        case Nil       => Prop.proved
        case c :: tail =>
          Try(runCommandInBrowser(c, s, b)).fold(Prop.exception(_), identity).flatMap { r =>
            if (!r.success) {
              val tc = b.page.ctx.getTestConfig
              Try(
                ScreenshotTaker.takeScreenshot(
                  b.page.driver,
                  tc.getScreenshotFolder,
                  TestChecker.screenshotName(suiteName, shortName),
                  tc.isChromeDriverSet
                )
              )
              Prop(prms => r)
            } else Prop(r) && nextCommand(runCommand(c, s), tail)
          }
      }

    nextCommand(initialState, allCommands.toList).map { r =>
      destroyBrowser(); r
    }
  }

  def statefulProp(shortName: String)(testCaseGen: Gen[Seq[Command]]): Prop =
    forAllNoShrink(testCaseGen)(tc => executeProp(shortName, tc))

  /** Registers a ScalaTest test that generates a command sequence and replays it against a browser.
    * `shortName` names both the test and any failure screenshot.
    *
    * `pos` is forwarded rather than left to be filled in here, so that the test's registered
    * location - what IntelliJ jumps to, and what any reporter reading `Location` shows - is the
    * suite's own call to this method rather than this line. It does not affect stack traces.
    */
  def statefulTest(shortName: String)(testCaseGen: Gen[Seq[Command]])(implicit
      pos: Position
  ): Unit =
    test(shortName)(check(statefulProp(shortName)(testCaseGen)))(pos)

  def applyCommands(s: State, commands: List[Command]): State = {
    commands.foldLeft(s)((s, c) => runCommand(c, s))
  }

  def generateCommands(f: State => Gen[List[Command]]): Gen[List[Command]] = {
    def gen(s: State, previous: List[Command]): Gen[List[Command]] = {
      if (previous.size > 500) sys.error("Generating too many commands: " + previous)
      f(s).flatMap { cl =>
        if (cl.isEmpty) Gen.const(previous) else gen(applyCommands(s, cl), previous ++ cl)
      }
    }
    gen(initialState, List.empty)
  }

  // for type inference
  def commandsWith[A](f: A)(pf: PartialFunction[A, Gen[List[Command]]]): Gen[List[Command]] = {
    pf.apply(f)
  }
}
