package com.tle.webtests.test.drm;

import static org.testng.Assert.assertEquals;

import com.tle.webtests.framework.TestInstitution;
import com.tle.webtests.pageobject.ErrorPage;
import com.tle.webtests.pageobject.LoginPage;
import com.tle.webtests.pageobject.viewitem.DRMAgreementPage;
import com.tle.webtests.test.AbstractTest;
import org.testng.annotations.Test;

@TestInstitution("vanilla")
public class DRMPrivilegeTest extends AbstractTest {
  private static final String DITEM_URL = "items/90ce974a-1534-d81d-f910-c0201bce2db1/1/";
  private static final String DPITEM_URL = "items/0c2b2d62-19a2-ce71-4d59-f852c33e6413/1/";
  private static final String VITEM_URL = "items/63810b7d-2534-d4ff-1d2f-ddae660f596d/1/";
  private static final String VPITEM_URL = "items/e98420d8-f010-513b-9aa5-74ece19fc0ec/1/";
  private static final String PAGE_HTML = "page.html";

  // Attachment requests render outside the New UI, so their error page is the legacy one.
  private void assertDenied() {
    assertEquals(
        new ErrorPage(context, new ErrorPage(context).usingNewUI())
            .get()
            .getMainErrorMessage(false),
        "Access denied");
  }

  // The item summary page renders in the New UI, so it denies access with the New UI error page.
  private void assertSummaryDenied() {
    assertEquals(new ErrorPage(context).get().getSubErrorMessage(true), "403 : Forbidden");
  }

  private void assertAgreement() {
    new DRMAgreementPage(context).get();
  }

  private void assertLogin() {
    new LoginPage(context).get();
  }

  private void openPage(String url) {
    context.getDriver().get(context.getBaseUrl() + url);
  }

  @Test
  public void testWithDiscover() {
    LoginPage loginPage = new LoginPage(context).load();
    loginPage.login("DRMPriv", "``````");
    openPage(DITEM_URL);
    assertAgreement();
    openPage(DITEM_URL + PAGE_HTML);
    assertDenied();
    loginPage.logout();
    openPage(DITEM_URL);
    assertAgreement();
    openPage(DITEM_URL + PAGE_HTML);
    loginPage.checkLoaded();
  }

  @Test
  public void testWithDiscoverNoPreview() {
    LoginPage loginPage = new LoginPage(context).load();
    loginPage.login("DRMPriv", "``````");
    openPage(DPITEM_URL);
    assertAgreement();
    openPage(DPITEM_URL + PAGE_HTML);
    assertDenied();
    loginPage.logout();
    openPage(DPITEM_URL);
    assertLogin();
    openPage(DPITEM_URL + PAGE_HTML);
    assertLogin();
  }

  @Test
  public void testWithView() {
    LoginPage loginPage = new LoginPage(context).load();
    loginPage.login("DRMPriv", "``````");
    openPage(VITEM_URL);
    assertAgreement();
    openPage(VITEM_URL + PAGE_HTML);
    assertAgreement();
    loginPage.logout();
    openPage(VITEM_URL);
    assertAgreement();
    openPage(VITEM_URL + PAGE_HTML);
    assertAgreement();
  }

  @Test
  public void testWithViewNoPreview() {
    LoginPage loginPage = new LoginPage(context).load();
    loginPage.login("DRMPriv", "``````");
    openPage(VPITEM_URL);
    assertAgreement();
    openPage(VPITEM_URL + PAGE_HTML);
    assertAgreement();
    loginPage.logout();
    openPage(VPITEM_URL);
    assertLogin();
    openPage(VPITEM_URL + PAGE_HTML);
    assertLogin();
  }

  @Test
  public void testWithNothing() {
    LoginPage loginPage = new LoginPage(context).load();
    loginPage.login("DRMNoPriv", "``````");
    openPage(VITEM_URL);
    assertSummaryDenied();
    openPage(VITEM_URL + PAGE_HTML);
    assertDenied();
  }
}
