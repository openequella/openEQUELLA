package com.tle.webtests.pageobject;

import static com.codeborne.selenide.Condition.exactValue;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

import com.codeborne.selenide.SelenideElement;
import com.tle.webtests.framework.PageContext;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;

public class LoginPage extends AbstractPage<LoginPage> {
  private static final String LOGIN_PATH = "logon.do";

  private static final By USERNAME_FIELD = By.id("username");
  private static final By PASSWORD_FIELD = By.id("password");
  private static final By LOGON_BUTTON = By.id("_logonButton");
  private static final By AUTO_LOGIN_LINK = By.className("autologinlink");
  private static final By OIDC_LOGIN_BUTTON = By.name("_oidcLoginSection_loginButton");
  private static final By LOGIN_FAILURE = By.name("login_failure");
  private static final By LOGIN_ERROR_DESCRIPTION = By.name("login_error_description");

  public LoginPage(PageContext context) {
    super(context, LOGON_BUTTON);
  }

  /**
   * Waits for the login button to be visible rather than merely present.
   *
   * <p>The button's id is in the DOM before the page has settled, so presence alone lets callers
   * start typing into a form that is about to be replaced (OEQ-3050).
   */
  @Override
  protected WebElement findLoadedElement() {
    return $(LOGON_BUTTON).shouldBe(visible).toWebElement();
  }

  @Override
  public LoginPage load() {
    // Clear session: redirection to Dashboard is possible here.
    // Note: In a public access institution this can redirect to the Dashboard instead of the login
    // page.
    loadPath(LOGIN_PATH + "?logout=true");

    // Force navigation: ensures we land on the actual login form.
    loadPath(LOGIN_PATH);

    return get();
  }

  public LoginPage logout() {
    return load();
  }

  public HomePage login(String username, String password) {
    loginWithRedirect(username, password);
    return new HomePage(context).get();
  }

  /**
   * Logs in and returns the HomePage, specifying whether the new UI is expected.
   *
   * @param username The username to log in with.
   * @param password The password to log in with.
   * @param isNewUI True if the new UI is expected, false otherwise.
   */
  public HomePage login(String username, String password, boolean isNewUI) {
    loginWithRedirect(username, password);
    return new HomePage(context, isNewUI).get();
  }

  public LoginNoticePage loginWithNotice(String username, String password) {
    loginWithRedirect(username, password);
    return new LoginNoticePage(context).get();
  }

  public LoginPage loginWithError(String username, String password) {
    loginWithRedirect(username, password);
    return get();
  }

  public String getLoginFailure() {
    return $(LOGIN_FAILURE).shouldBe(visible).getText();
  }

  /**
   * Retrieves the errors displayed on the login page. This static method is typically used in tests
   * that do not require a {@code LoginPage} instance.
   */
  public static String getLoginErrorDetails() {
    return $(LOGIN_ERROR_DESCRIPTION).shouldBe(visible).getText();
  }

  /**
   * Enters the credentials and submits the form.
   *
   * <p>The username is read back before submitting because a render arriving mid-entry clears the
   * fields; the click then submits blank credentials, the server answers with a fresh login page,
   * and the caller waits out its timeout for a page that will never arrive (OEQ-3050). Checking the
   * one field is enough, because the render replaces both together.
   */
  public void loginWithRedirect(String username, String password) {
    enterCredential(USERNAME_FIELD, username);
    enterCredential(PASSWORD_FIELD, password);
    $(USERNAME_FIELD).shouldHave(exactValue(username));

    $(LOGON_BUTTON).click();
  }

  private void enterCredential(By field, String credential) {
    SelenideElement input = $(field);
    input.clear();
    input.sendKeys(credential);
  }

  public HomePage autoLogin() {
    $(AUTO_LOGIN_LINK).click();
    return new HomePage(context).get();
  }

  public boolean hasAutoLogin() {
    return $(AUTO_LOGIN_LINK).is(visible);
  }

  public boolean hasOidcLoginButton() {
    return $(OIDC_LOGIN_BUTTON).is(visible);
  }

  public void loginWithOidc() {
    $(OIDC_LOGIN_BUTTON).click();
  }
}
