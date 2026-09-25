package equellatests.tests

import com.tle.webtests.framework.PageContext
import equellatests.SingleSessionBrowserTest
import equellatests.instgen.fiveo.autoTestLogon
import equellatests.pages.{LoginNoticeEditorPage, LoginPage}
import org.openqa.selenium.By
import org.scalatest.Assertion
import org.scalatest.funsuite.AnyFunSuite
import testng.annotation.NewUIOnly

import java.util.UUID

/** Login notices are institution-wide state, so this suite must not run alongside anything else
  * touching the `fiveo` institution — which is why `tests.parallel` is honoured in
  * autotest/build.sbt.
  */
@NewUIOnly
class LoginNoticeMenuTest extends AnyFunSuite with SingleSessionBrowserTest {

  private val DISALLOWED_CONTENT_MESSAGE =
    "This notice contains content that is not allowed and could not be saved. Please refer to documentation for more information."

  private val loginNoticeOnLoginScreen = By.id("loginNotice")

  /** Notices are verified by reading them back, so each must differ from whatever the last run left
    * behind — against a fixed value a save that did nothing would still read as expected.
    */
  private def freshNotice(): String = s"Login notice ${UUID.randomUUID()}"

  browserTest("pre login notice creation")(autoTestLogon) { context =>
    val page   = LoginNoticeEditorPage(context).load()
    val notice = freshNotice()
    page.setPreLoginNotice(notice)
    page.load()
    assert(page.getPreNoticeFieldContents == notice)
  }

  browserTest("post login notice creation")(autoTestLogon) { context =>
    val page   = LoginNoticeEditorPage(context).load()
    val notice = freshNotice()
    page.setPostLoginNotice(notice)
    page.load()
    assert(page.getPostNoticeFieldContents == notice)
  }

  browserTest("pre login notice clear")(autoTestLogon) { context =>
    val page = LoginNoticeEditorPage(context).load()
    page.setPreLoginNotice(freshNotice())
    page.clearPreLoginNotice()
    page.load()
    assert(page.getPreNoticeFieldContents == "")
  }

  browserTest("post login notice clear")(autoTestLogon) { context =>
    val page = LoginNoticeEditorPage(context).load()
    page.setPostLoginNotice(freshNotice())
    page.load()
    page.clearPostLoginNotice()
    page.load()
    assert(page.getPostNoticeFieldContents == "")
  }

  browserTest("prove existence on login page after creation")(autoTestLogon) { context =>
    val page   = LoginNoticeEditorPage(context).load()
    val notice = freshNotice()
    page.setPreLoginNotice(notice)
    page.load()

    val loginPage = LoginPage(context).load()
    assert(loginPage.findElementO(loginNoticeOnLoginScreen).get.getText == notice)
  }

  browserTest("prove non-existence on login page after clear")(autoTestLogon) { context =>
    val page = LoginNoticeEditorPage(context).load()
    page.setPreLoginNotice(freshNotice())
    page.load()
    page.clearPreLoginNotice()
    page.load()

    val loginPage = LoginPage(context).load()
    assert(loginPage.findElementO(loginNoticeOnLoginScreen).isEmpty)
  }

  browserTest("pre-login notice preserves trusted local images on login screen")(autoTestLogon) {
    context =>
      val page          = LoginNoticeEditorPage(context).load()
      val localImageURL = context.getBaseUrl + "api/theme/newLogo.png"
      page.setPreLoginNoticeWithImageURL(localImageURL)
      page.save()

      val loginPage = LoginPage(context).load()
      assert(loginPage.loginNoticeHasImageWithSrc(localImageURL))
  }

  browserTest("pre login notice content sanitisation rejects an untrusted image, saving nothing")(
    autoTestLogon
  ) { context =>
    saveInvalidContentAndAssert(
      context,
      _.setPreLoginNoticeWithImageURL("https://example.com/badImage.png")
    )
  }

  browserTest(
    "pre login notice content sanitisation rejects a javascript: link, saving nothing"
  )(autoTestLogon) { context =>
    saveInvalidContentAndAssert(
      context,
      _.setPreLoginNoticeWithLinkURL("javascript:alert('TEST')", "bad link")
    )
  }

  private def saveInvalidContentAndAssert(
      context: PageContext,
      insertDisallowedContent: LoginNoticeEditorPage => Unit
  ): Assertion = {
    val page            = LoginNoticeEditorPage(context).load()
    val originalContent = page.getPreNoticeFieldContents

    insertDisallowedContent(page)
    page.saveExpectingRejection(DISALLOWED_CONTENT_MESSAGE)

    // Not silently corrected and saved - the whole save is refused, so reloading the editor
    // must show nothing changed.
    page.load()
    assert(page.getPreNoticeFieldContents == originalContent)
  }
}
