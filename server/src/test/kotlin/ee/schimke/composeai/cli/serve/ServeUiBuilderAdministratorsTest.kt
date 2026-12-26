package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.uibuilder.service.AuthenticatedUiBuilderActor
import kotlin.test.assertFalse
import kotlin.test.assertTrue

val ServeUiBuilderAdministratorsTest by testSuite {
  testFixture {
    object {
      val administrators = ServeUiBuilderAdministrators(setOf("github:YSchimke"))
    }
  }
    .asContextForEach {
      test("github login matching is case insensitive") {
        assertTrue(administrators.containsGithubLogin("yschimke"))
        assertFalse(administrators.containsGithubLogin("someone-else"))
      }

      test("only the actor's own id makes it an administrator") {
        assertTrue(administrators.contains(AuthenticatedUiBuilderActor("github:yschimke")))
        assertFalse(
          administrators.contains(
            AuthenticatedUiBuilderActor(
              actorId = "agent-grant:temporary",
              onBehalfOfActorId = "github:yschimke",
            ),
          ),
          "a grant approved by an administrator does not administer the host",
        )
        assertFalse(
          administrators.contains(
            AuthenticatedUiBuilderActor("github:guest", onBehalfOfActorId = "github:yschimke"),
          ),
        )
        assertFalse(administrators.contains(AuthenticatedUiBuilderActor("github:someone-else")))
      }
    }
}
