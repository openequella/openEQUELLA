package com.tle.core.filesystem.staging.service

import com.tle.common.security.SecurityConstants.{CREATE_ITEM, EDIT_ITEM}
import com.tle.core.filesystem.staging.dao.StagingDao
import com.tle.core.filesystem.staging.service.impl.StagingServiceImpl
import com.tle.core.filesystem.staging.token.{StagingFileRef, StagingFileUrl}
import com.tle.core.institution.InstitutionService
import com.tle.core.item.standard.operations.CurrentUserFixture
import com.tle.core.security.TLEAclManager
import com.tle.core.services.FileSystemService
import com.tle.exceptions.{AccessDeniedException, PrivilegeRequiredException}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{mock, when}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table

import java.util
import java.util.UUID
import scala.jdk.CollectionConverters._

class StagingServiceImplTest extends AnyFunSpec with Matchers with CurrentUserFixture {

  private val INSTITUTION_URL = "https://institution.example/inst/"

  private def newStagingService(
      aclService: TLEAclManager = mock(classOf[TLEAclManager]),
      institutionService: InstitutionService = mock(classOf[InstitutionService])
  ): StagingServiceImpl =
    new StagingServiceImpl(
      mock(classOf[StagingDao]),
      mock(classOf[FileSystemService]),
      aclService,
      institutionService
    )

  /** A service whose ACL manager reports the given staging privileges as granted. */
  private def mockStagingServiceWithGrantedAcl(privileges: String*): StagingServiceImpl = {
    val aclService = mock(classOf[TLEAclManager])
    when(aclService.filterNonGrantedPrivileges(any[util.Collection[String]]()))
      .thenReturn(privileges.toSet.asJava)
    newStagingService(aclService = aclService)
  }

  /** A service in an institution at [[INSTITUTION_URL]]. */
  private def mockStagingServiceInInstitution(): StagingServiceImpl = {
    val institutionService = mock(classOf[InstitutionService])
    when(institutionService.institutionalise(any[String]()))
      .thenAnswer(invocation => INSTITUTION_URL + invocation.getArgument[String](0))
    newStagingService(institutionService = institutionService)
  }

  /** Each set of granted privileges that is enough for a logged-in user to use staging. */
  private val STAGING_GRANTS = Table(
    "granted privileges",
    Seq(CREATE_ITEM),
    Seq(EDIT_ITEM),
    Seq(CREATE_ITEM, EDIT_ITEM)
  )

  describe("checkStagingPrivileges") {
    it("refuses a guest even when the guest holds the staging privileges") {
      asGuest()
      forAll(STAGING_GRANTS) { granted =>
        an[AccessDeniedException] should be thrownBy
          mockStagingServiceWithGrantedAcl(granted: _*).checkStagingPrivileges()
      }
    }

    it("refuses a logged-in user without CREATE_ITEM or EDIT_ITEM") {
      asOrdinaryUser()
      a[PrivilegeRequiredException] should be thrownBy
        mockStagingServiceWithGrantedAcl().checkStagingPrivileges()
    }

    it("allows a logged-in user holding CREATE_ITEM or EDIT_ITEM") {
      asOrdinaryUser()
      forAll(STAGING_GRANTS) { granted =>
        noException should be thrownBy
          mockStagingServiceWithGrantedAcl(granted: _*).checkStagingPrivileges()
      }
    }
  }

  describe("getStagingFileUrl") {
    it("gives the staging file's URL in the current institution") {
      val file = StagingFileRef(UUID.randomUUID().toString, "page.html")

      mockStagingServiceInInstitution().getStagingFileUrl(file) shouldBe
        INSTITUTION_URL + StagingFileUrl.getPath(file)
    }
  }
}
