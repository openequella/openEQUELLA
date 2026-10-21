package com.tle.webtests.test;

import com.tle.webtests.framework.PageContext;
import com.tle.webtests.pageobject.HomePage;
import com.tle.webtests.pageobject.LoginPage;
import io.github.openequella.AutoTestUsers;

public class AbstractSessionTest extends AbstractTest {
  public static String GENERIC_TESTING_COLLECTION = "Generic Testing Collection";
  public static final String AUTOTEST_LOGON = AutoTestUsers.USERNAME();
  public static final String AUTOTEST_LOW_PRIVILEGE_LOGON = AutoTestUsers.LOW_PRIVILEGE_USERNAME();
  public static final String AUTOTEST_PASSWD = AutoTestUsers.PASSWORD();

  protected String lastUsername;
  protected String lastPassword;
  protected boolean notice;

  public HomePage logon(PageContext context, String username, String password) {
    HomePage login = new LoginPage(context).load().login(username, password);
    this.lastUsername = username;
    this.lastPassword = password;
    notice = false;
    return login;
  }

  public HomePage logon(String username, String password) {
    return logon(context, username, password);
  }

  public HomePage logon(String username, String password, PageContext context) {
    return logon(context, username, password);
  }

  public HomePage logon() {
    return logon(AUTOTEST_LOGON, AUTOTEST_PASSWD);
  }

  public HomePage logonAsLowPrivilegeUser() {
    return logon(AUTOTEST_LOW_PRIVILEGE_LOGON, AUTOTEST_PASSWD);
  }

  /**
   * Logs in with the specified username and password but does not update the internal username and
   * password. (Thereby it _only_ does a logon.)
   *
   * <p>Expects to arrive at the Home Page / Dashboard.
   */
  public void logonOnly(String username, String password) {
    new LoginPage(context).load().login(username, password);
  }

  public void logonWithNotice(String username, String password) {
    new LoginPage(context).load().loginWithNotice(username, password).acceptNotice();
    this.lastUsername = username;
    this.lastPassword = password;
    this.notice = true;
  }

  public void logonWithNotice(String username, String password, PageContext context) {
    new LoginPage(context).load().loginWithNotice(username, password).acceptNotice();
    this.lastUsername = username;
    this.lastPassword = password;
    this.notice = true;
  }

  public HomePage logonToHome(String username, String password) {
    logon(username, password);
    return new HomePage(context).load();
  }

  public LoginPage logout() {
    return new LoginPage(context).logout();
  }

  public LoginPage logout(PageContext context) {
    return new LoginPage(context).logout();
  }
}
