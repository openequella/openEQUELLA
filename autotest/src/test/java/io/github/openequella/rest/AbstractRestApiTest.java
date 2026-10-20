package io.github.openequella.rest;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.tle.webtests.framework.TestConfig;
import com.tle.webtests.framework.TestInstitution;
import io.github.openequella.AutoTestUsers;
import java.io.IOException;
import org.apache.commons.httpclient.HttpMethod;
import org.apache.commons.httpclient.methods.EntityEnclosingMethod;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;

/**
 * TestNG base for REST API tests. The scaffolding itself lives in {@link RestApiSession}, which is
 * shared with the ScalaTest equivalent, {@link RestApiTestSuite}; this class only adds the TestNG
 * lifecycle.
 */
@TestInstitution("rest")
public class AbstractRestApiTest {
  protected static final String USERNAME = AutoTestUsers.USERNAME();
  protected static final String USER_UUID = AutoTestUsers.USER_UUID();
  protected static final String LOW_PRIVILEGE_USERNAME = AutoTestUsers.LOW_PRIVILEGE_USERNAME();
  protected static final String PASSWORD = AutoTestUsers.PASSWORD();

  protected TestConfig testConfig = null;

  protected final RestApiSession session = new RestApiSession(getTestConfig().getInstitutionUrl());
  protected final ObjectMapper mapper = session.mapper();
  protected final AuthHelper authHelper = session.authHelper();

  protected TestConfig getTestConfig() {
    if (testConfig == null) {
      testConfig = new TestConfig(AbstractRestApiTest.class);
    }
    return testConfig;
  }

  public void loginAsLowPrivilegeUser() throws IOException {
    session.login(LOW_PRIVILEGE_USERNAME, PASSWORD);
  }

  @BeforeClass
  public void login() throws IOException {
    session.login(USERNAME, PASSWORD);
  }

  @AfterClass
  public void logout() throws IOException {
    session.logout();
  }

  protected int makeClientRequest(HttpMethod method) throws IOException {
    return session.execute(method);
  }

  protected int makeClientRequestWithEntity(EntityEnclosingMethod method, ObjectNode entity)
      throws IOException {
    return session.executeWithEntity(method, entity);
  }

  protected boolean hasAuthenticatedSession() {
    return session.hasAuthenticatedSession();
  }
}
