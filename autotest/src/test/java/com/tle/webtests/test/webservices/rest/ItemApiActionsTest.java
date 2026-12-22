package com.tle.webtests.test.webservices.rest;

import com.dytech.devlib.PropBagEx;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.tle.webtests.pageobject.viewitem.ItemId;
import java.io.IOException;
import java.util.List;
import org.apache.commons.lang3.tuple.Pair;
import org.apache.http.HttpStatus;
import org.testng.annotations.Test;

public class ItemApiActionsTest extends AbstractItemApiTest {
  private static final String OAUTH_CLIENT_ID = "ItemApiActionsTestClient";
  private static final String OAUTH_NOPRIVS_CLIENT_ID = "ItemApiActionsTestNoPrivsClient";

  private static final String ACTION_RESET = "reset";
  private static final String STATUS_LIVE = "live";
  private static final String STATUS_MODERATING = "moderating";
  private static final String GUEST_TOKEN = null;

  @Override
  protected void addOAuthClients(List<Pair<String, String>> clients) {
    clients.add(Pair.of(OAUTH_CLIENT_ID, "AutoTest"));
    clients.add(Pair.of(OAUTH_NOPRIVS_CLIENT_ID, "RESTNoPrivs"));
  }

  private String createSimpleItem() throws IOException {
    String token = getToken();
    ObjectNode item = createItemJson(COLLECTION_ATTACHMENTS);
    item = createItem(item.toString(), token);
    asserter.assertStatus(item, STATUS_LIVE);
    ItemId itemId = addDeletable(item);
    return getItemUri(itemId);
  }

  @Test
  public void testRedraft() throws IOException {
    String token = getToken();
    String itemUri = createSimpleItem();
    assertResponse(itemAction(itemUri, "redraft", token), HttpStatus.SC_OK, "Couldn't redraft");
    ObjectNode item = getItem(itemUri, null, token);
    asserter.assertStatus(item, "draft");
  }

  @Test
  public void testArchive() throws IOException {
    String token = getToken();
    String itemUri = createSimpleItem();
    assertResponse(itemAction(itemUri, "archive", token), HttpStatus.SC_OK, "Couldn't archive");
    ObjectNode item = getItem(itemUri, null, token);
    asserter.assertStatus(item, "archived");
    assertResponse(
        itemAction(itemUri, "reactivate", token), HttpStatus.SC_OK, "Couldn't reactivate");
    item = getItem(itemUri, null, token);
    asserter.assertStatus(item, STATUS_LIVE);
  }

  @Test
  public void testSuspend() throws IOException {
    String token = getToken();
    String itemUri = createSimpleItem();
    assertResponse(itemAction(itemUri, "suspend", token), HttpStatus.SC_OK, "Couldn't suspend");
    ObjectNode item = getItem(itemUri, null, token);
    asserter.assertStatus(item, "suspended");
    assertResponse(itemAction(itemUri, "resume", token), HttpStatus.SC_OK, "Couldn't resume");
    item = getItem(itemUri, null, token);
    asserter.assertStatus(item, STATUS_LIVE);
  }

  @Test
  public void testRestore() throws IOException {
    String token = getToken();
    String itemUri = createSimpleItem();
    assertResponse(deleteResource(itemUri, token), 204, "Couldn't delete");
    ObjectNode item = getItem(itemUri, null, token);
    asserter.assertStatus(item, "deleted");
    assertResponse(itemAction(itemUri, "restore", token), HttpStatus.SC_OK, "Couldn't restore");
    item = getItem(itemUri, null, token);
    asserter.assertStatus(item, STATUS_LIVE);
  }

  @Test
  public void testReset() throws IOException {
    String token = getToken();
    String itemUri = createLiveItemPendingModeration();

    assertResponse(itemAction(itemUri, ACTION_RESET, token), HttpStatus.SC_OK, "Couldn't reset");

    assertItemStatus(itemUri, STATUS_MODERATING);
  }

  @Test
  public void testResetDeniedForGuest() throws IOException {
    String itemUri = createLiveItemPendingModeration();

    assertResetForbidden(itemUri, GUEST_TOKEN);
  }

  @Test
  public void testResetDeniedWithoutManageWorkflow() throws IOException {
    String itemUri = createLiveItemPendingModeration();

    assertResetForbidden(itemUri, requestToken(OAUTH_NOPRIVS_CLIENT_ID));
  }

  @Test
  public void testResetDeniedWithoutWorkflow() throws IOException {
    String itemUri = createSimpleItem();

    assertResetForbidden(itemUri, getToken());
  }

  /**
   * Creates a live item in a moderated collection, edited so that its workflow's decision node
   * would send it to the moderation step if the workflow were reset.
   */
  private String createLiveItemPendingModeration() throws IOException {
    String token = getToken();
    ObjectNode item = createItem(createItemJson(COLLECTION_MODERATE).toString(), token);
    asserter.assertStatus(item, STATUS_LIVE);
    String itemUri = getItemUri(addDeletable(item));

    PropBagEx metadata = new PropBagEx();
    metadata.setNode("item/controls/checkboxes", true);
    item.put("metadata", metadata.toString());
    assertResponse(
        putItem(itemUri, item.toString(), token, true), HttpStatus.SC_OK, "Couldn't edit item");
    assertItemStatus(itemUri, STATUS_LIVE);
    return itemUri;
  }

  private void assertResetForbidden(String itemUri, String token) throws IOException {
    assertResponse(
        itemAction(itemUri, ACTION_RESET, token),
        HttpStatus.SC_FORBIDDEN,
        "Reset should have been refused");
    assertItemStatus(itemUri, STATUS_LIVE);
  }

  private void assertItemStatus(String itemUri, String status) throws IOException {
    asserter.assertStatus(getItem(itemUri, null, getToken()), status);
  }
}
