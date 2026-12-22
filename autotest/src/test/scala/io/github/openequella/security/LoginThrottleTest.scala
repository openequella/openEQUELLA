package io.github.openequella.security

import com.tle.webtests.framework.TestInstitution
import com.tle.webtests.pageobject.LoginPage
import com.tle.webtests.test.AbstractSessionTest
import org.testng.Assert.assertEquals
import org.testng.annotations.Test

import java.util.UUID

@TestInstitution("fiveo")
class LoginThrottleTest extends AbstractSessionTest {

  private val WRONG_PASSWORD      = "not-the-password"
  private val INVALID_CREDENTIALS = "Sorry, the details you supplied were invalid."
  private val THROTTLED = "Too many failed login attempts. Please wait a moment and try again."

  @Test(description =
    "The logon form should ask the user to wait once too many attempts have failed"
  )
  def showsThrottleMessage(): Unit = {
    val username = s"throttle-test-${UUID.randomUUID()}"
    val page     = new LoginPage(context).load()

    // Showing the bad credential error in the first 5 attempts.
    (1 to 5).foreach { attempt =>
      assertEquals(
        page.loginWithError(username, WRONG_PASSWORD).getLoginFailure,
        INVALID_CREDENTIALS,
        s"Attempt $attempt should have been refused as an ordinary bad password"
      )
    }

    // Showing the too many request error from the sixth attempt.
    assertEquals(
      page.loginWithError(username, WRONG_PASSWORD).getLoginFailure,
      THROTTLED,
      "The attempt past the threshold should have been refused as throttled"
    )
  }
}
