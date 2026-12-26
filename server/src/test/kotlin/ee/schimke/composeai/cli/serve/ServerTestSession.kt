package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.TestSession
import de.infix.testBalloon.framework.core.coroutineContext
import java.util.concurrent.Executors
import kotlinx.coroutines.asCoroutineDispatcher

/**
 * Runs this module's tests concurrently, in one JVM.
 *
 * A suite that changes something the whole JVM shares, such as a system property or `System.out`,
 * says `testSuite(compartment = { TestCompartment.Sequential })`, and runs while nothing else does.
 *
 * The tests get their own threads rather than `Dispatchers.Default`: many of them block on code
 * that itself needs `Dispatchers.Default`, and would starve it.
 */
class ServerTestSession :
  TestSession(
    testConfig = DefaultConfiguration.coroutineContext(testThreads),
    defaultCompartment = { TestCompartment.Concurrent },
  )

private val testThreads =
  Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()) { task ->
      Thread(task, "server-test").apply { isDaemon = true }
    }
    .asCoroutineDispatcher()
