/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tle.web.remoting.graphql.provider

import com.tle.beans.entity.{BaseEntity, BaseEntityLabel}
import com.tle.common.EntityPack
import com.tle.common.usermanagement.user.{CurrentUser, UserState}
import com.tle.core.entity.service.AbstractEntityService
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.web.remoting.graphql.ErrorCode
import org.mockito.Mockito.{RETURNS_DEEP_STUBS, mock, when}
import org.scalatest.EitherValues
import org.scalatest.matchers.should.Matchers

trait BaseEntityProviderTestFixture extends Matchers with EitherValues {

  protected val ENTITY_NAME  = "TestEntity"
  protected val ENTITY_ID    = 123L
  protected val ENTITY_UUID  = "a1b2c3d4-0000-0000-0000-000000000000"
  protected val STAGING_ID   = "new-staging-id"
  protected val CURRENT_USER = "current-user"

  // Just the ZIP signature ("PK\3\4") - the service is mocked, so it is never actually unzipped.
  protected val ZIP_BYTES = Array[Byte](0x50, 0x4b, 0x03, 0x04)

  protected val EDITABLE_ID     = 1L
  protected val EDITABLE_UUID   = "uuid-1"
  protected val UNEDITABLE_ID   = 2L
  protected val UNEDITABLE_UUID = "uuid-2"

  protected val EditableLabel =
    new BaseEntityLabel(EDITABLE_ID, EDITABLE_UUID, 10L, "owner")

  protected val UneditableLabel =
    new BaseEntityLabel(UNEDITABLE_ID, UNEDITABLE_UUID, 20L, "owner")

  /** The GraphQL representation used by [[TestProvider]] - simply the entity UUID, so these tests
    * only exercise the base provider behaviour.
    */
  protected val toTestGraphQL: BaseEntity => String = _.getUuid

  protected class TestProvider(
      service: AbstractEntityService[_, BaseEntity],
      stagingService: StagingService = mock(classOf[StagingService])
  ) extends AbstractBaseEntityProvider[BaseEntity, String](
        ENTITY_NAME,
        service,
        stagingService,
        toTestGraphQL,
        uuid => entity(uuid = uuid)
      )

  protected def providerFor(
      setup: AbstractEntityService[_, BaseEntity] => Unit = _ => ()
  ): TestProvider = providerWithService(setup)._1

  /** Like [[providerFor]], but also returns the mock service, for tests which verify the calls made
    * to it.
    */
  protected def providerWithService(
      setup: AbstractEntityService[_, BaseEntity] => Unit = _ => ()
  ): (TestProvider, AbstractEntityService[_, BaseEntity]) = {
    val service = mock(classOf[AbstractEntityService[_, BaseEntity]])
    setup(service)
    (new TestProvider(service), service)
  }

  protected def entity(id: Long = ENTITY_ID, uuid: String = ENTITY_UUID): BaseEntity = {
    val entity = new BaseEntity()
    entity.setId(id)
    entity.setUuid(uuid)
    entity
  }

  protected def assertNotFound(
      result: Either[ProviderError, _],
      expectedValue: String
  ): Unit = {
    val error = result.left.value

    error.cause shouldBe ErrorCode.NOT_FOUND.toString
    error.message should include(ENTITY_NAME)
    error.message should include(expectedValue)
  }

  protected def entityPack(stagingId: String): EntityPack[BaseEntity] =
    new EntityPack(entity(), stagingId)

  /** Runs `f` with `userId` set as the current user, restoring the previous user state afterwards
    * so the state does not leak into other tests on the same thread.
    */
  protected def withCurrentUser[A](userId: String)(f: => A): A = {
    val userState = mock(classOf[UserState], RETURNS_DEEP_STUBS)
    when(userState.getUserBean.getUniqueID).thenReturn(userId)

    val originalState = CurrentUser.getUserState
    CurrentUser.setUserState(userState)
    try f
    finally CurrentUser.setUserState(originalState)
  }
}
