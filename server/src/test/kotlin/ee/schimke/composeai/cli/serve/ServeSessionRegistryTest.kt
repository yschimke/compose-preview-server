package ee.schimke.composeai.cli.serve

import de.infix.testBalloon.framework.core.testSuite
import ee.schimke.composeai.daemon.protocol.PreviewOverrides
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

val ServeSessionRegistryTest by testSuite {
  testFixture {
    object {
      /** Opens a fresh fake host per call; records how many times it ran. */
      inner class Opener(private val streaming: Boolean = false) :
        (ServeSessionState) -> ServeRenderHost? {
        val opened = AtomicInteger(0)

        override fun invoke(state: ServeSessionState): ServeRenderHost {
          opened.incrementAndGet()
          return ServeRenderHost(
            session = FakeRenderSession(newRenderRoot(), streaming = streaming),
            previews = state.previews,
            label = state.label,
            renderTimeoutSeconds = 30,
          )
        }
      }

      /** A factory that builds a state per id (except "missing") and counts builds. */
      inner class CountingFactory : ServeSessionFactory {
        val built = AtomicInteger(0)

        override fun create(sessionId: String): ServeSessionState? {
          if (sessionId == "missing") return null
          built.incrementAndGet()
          return stateFor(sessionId)
        }
      }
    }
  }
    .asContextForEach {
      /**
       * Suspension closes the outgoing daemon outside the registry lock, so for a moment the host
       * is null while the daemon lives. A resume in that window must wait, not open a second daemon
       * and overshoot the live-seat / memory budget.
       */
      test("a resume waits for the outgoing daemon to finish closing") {
        val clock = AtomicLong(0)
        val opener = Opener()
        val releaseClose = CountDownLatch(1)
        val closeStarted = CountDownLatch(1)
        val closeFinished = AtomicBoolean(false)
        // Wrap the opened host so its close() parks until the test lets it go.
        val blockingOpener: (ServeSessionState) -> ServeHost? = { state ->
          val delegate = opener(state)
          object : ServeHost by delegate {
            override fun close() {
              closeStarted.countDown()
              // Bounded, so a regression fails rather than hanging CI.
              releaseClose.await(10, TimeUnit.SECONDS)
              delegate.close()
              closeFinished.set(true)
            }
          }
        }
        ServeSessionRegistry(
            open = blockingOpener,
            idleTimeoutMillis = 10,
            reaperIntervalMillis = 0,
            clock = { clock.get() },
          )
          .use { reg ->
            try {
              reg.register("a", stateFor("a"))
              assertNotNull(reg.acquire("a"))
              assertEquals(1, opener.opened.get())

              clock.set(100)
              val suspender = Thread { reg.suspendIdle() }.apply { start() }
              assertTrue(closeStarted.await(5, TimeUnit.SECONDS), "the suspension started closing")

              // The host is detached but its daemon is still shutting down. A resume now must
              // block.
              val resumed = AtomicReference<ServeHost?>(null)
              val resumeReturned = CountDownLatch(1)
              Thread {
                resumed.set(reg.acquire("a"))
                resumeReturned.countDown()
              }
                .start()
              assertTrue(
                !resumeReturned.await(300, TimeUnit.MILLISECONDS),
                "the resume must not complete while the previous daemon is still closing",
              )
              assertEquals(
                1,
                opener.opened.get(),
                "no second daemon is opened alongside the closing one",
              )

              // Let the close finish; the parked resume then opens exactly one replacement.
              releaseClose.countDown()
              assertTrue(
                resumeReturned.await(5, TimeUnit.SECONDS),
                "the resume completes once closed",
              )
              suspender.join(5_000)
              assertTrue(
                closeFinished.get(),
                "the outgoing daemon closed before the replacement opened",
              )
              assertNotNull(resumed.get())
              assertEquals(2, opener.opened.get(), "exactly one replacement daemon")
            } finally {
              // Never leave a blocked close() parked — an assertion failure above would otherwise
              // stall the registry's own close() inside use{}.
              releaseClose.countDown()
            }
          }
      }

      /**
       * Re-opening a suspended catalog launches its daemon (seconds to a minute); a slow open must
       * hold up only its own session, not the registry lock.
       */
      test("a slow resume of one session does not stall another") {
        val opener = Opener()
        val openStarted = CountDownLatch(1)
        val releaseOpen = CountDownLatch(1)
        val slowOpener: (ServeSessionState) -> ServeHost? = { state ->
          if (state.label == "slow") {
            openStarted.countDown()
            // Bounded, so a regression fails rather than hanging CI.
            releaseOpen.await(10, TimeUnit.SECONDS)
          }
          opener(state)
        }
        ServeSessionRegistry(open = slowOpener, reaperIntervalMillis = 0).use { reg ->
          try {
            reg.register("slow", stateFor("slow"))
            reg.register("fast", stateFor("fast"))

            val first = AtomicReference<ServeHost?>(null)
            val second = AtomicReference<ServeHost?>(null)
            val firstThread = Thread { first.set(reg.lease("slow")?.host) }.apply { start() }
            assertTrue(openStarted.await(5, TimeUnit.SECONDS), "the slow open started")
            val secondThread = Thread { second.set(reg.acquire("slow")) }.apply { start() }

            // While "slow" is still opening, an unrelated session leases straight through.
            val fastLeased = CountDownLatch(1)
            Thread { reg.lease("fast")?.let { fastLeased.countDown() } }.start()
            assertTrue(
              fastLeased.await(2, TimeUnit.SECONDS),
              "another session must not wait behind a slow open",
            )
            assertNull(
              reg.peekHost("slow"),
              "the slow session is not resident until its open returns",
            )

            releaseOpen.countDown()
            firstThread.join(5_000)
            secondThread.join(5_000)
            assertNotNull(first.get())
            assertSame(first.get(), second.get(), "a concurrent caller shares the one opened host")
            assertEquals(2, opener.opened.get(), "one open per session, never a duplicate")
          } finally {
            releaseOpen.countDown()
          }
        }
      }

      test("a host opened for a session retired mid-open is closed, not leaked") {
        val openStarted = CountDownLatch(1)
        val releaseOpen = CountDownLatch(1)
        val closed = AtomicBoolean(false)
        val opener = Opener()
        val slowOpener: (ServeSessionState) -> ServeHost? = { state ->
          openStarted.countDown()
          releaseOpen.await(10, TimeUnit.SECONDS)
          val delegate = opener(state)
          object : ServeHost by delegate {
            override fun close() {
              closed.set(true)
              delegate.close()
            }
          }
        }
        ServeSessionRegistry(open = slowOpener, reaperIntervalMillis = 0).use { reg ->
          try {
            reg.register("a", stateFor("a"))
            val result = AtomicReference<ServeHost?>(null)
            val leaser = Thread { result.set(reg.acquire("a")) }.apply { start() }
            assertTrue(openStarted.await(5, TimeUnit.SECONDS))
            assertTrue(reg.unregister("a"), "retiring does not wait for the open")
            releaseOpen.countDown()
            leaser.join(5_000)
            assertNull(result.get(), "a retired session hands out no host")
            assertTrue(closed.get(), "the orphaned host was closed")
          } finally {
            releaseOpen.countDown()
          }
        }
      }

      test("callers queued behind an open of a retired session open nothing of their own") {
        val openStarted = CountDownLatch(1)
        val releaseOpen = CountDownLatch(1)
        val opener = Opener()
        val slowOpener: (ServeSessionState) -> ServeHost? = { state ->
          openStarted.countDown()
          releaseOpen.await(10, TimeUnit.SECONDS)
          opener(state)
        }
        ServeSessionRegistry(open = slowOpener, reaperIntervalMillis = 0).use { reg ->
          try {
            reg.register("a", stateFor("a"))
            val first = Thread { reg.acquire("a") }.apply { start() }
            assertTrue(openStarted.await(5, TimeUnit.SECONDS))
            val queued = List(3) { Thread { reg.acquire("a") }.apply { start() } }
            Thread.sleep(100) // let the queued callers park on the open
            assertTrue(reg.unregister("a"))
            releaseOpen.countDown()
            first.join(5_000)
            queued.forEach { it.join(5_000) }
            assertEquals(1, opener.opened.get(), "only the original open ran")
          } finally {
            releaseOpen.countDown()
          }
        }
      }

      test("closing the registry releases a caller waiting on another's open") {
        val openStarted = CountDownLatch(1)
        val releaseOpen = CountDownLatch(1)
        val opener = Opener()
        val slowOpener: (ServeSessionState) -> ServeHost? = { state ->
          openStarted.countDown()
          releaseOpen.await(10, TimeUnit.SECONDS)
          opener(state)
        }
        val reg = ServeSessionRegistry(open = slowOpener, reaperIntervalMillis = 0)
        try {
          reg.register("a", stateFor("a"))
          Thread { reg.acquire("a") }.start()
          assertTrue(openStarted.await(5, TimeUnit.SECONDS))
          val waiterReturned = CountDownLatch(1)
          val waited = AtomicReference<ServeHost?>(null)
          Thread {
            waited.set(reg.acquire("a"))
            waiterReturned.countDown()
          }
            .start()
          Thread.sleep(100) // let the waiter park on the open
          reg.close()
          assertTrue(
            waiterReturned.await(2, TimeUnit.SECONDS),
            "a closed registry must not keep a waiter parked behind a stuck open",
          )
          assertNull(waited.get())
        } finally {
          releaseOpen.countDown()
        }
      }

      test("a reserved route name is never bound to a session") {
        // No session may be named after a top-level route: `api` is unreachable at `/api/` on the
        // main
        // host but would be served by `/{system}/` on a site host. Ids are bound in `register` and
        // in
        // the on-demand fork in `entryFor` (a `--revisions` ref), so both refuse.
        val opener = Opener()
        val factory = CountingFactory()
        ServeSessionRegistry(open = opener, factory = factory, reaperIntervalMillis = 0).use { reg
          ->
          for (reserved in listOf("api", "status", "render", "p", "rc-fonts")) {
            assertNull(reg.acquire(reserved), "'$reserved' must not be forked into a session")
            assertNull(reg.peekHost(reserved))
            assertTrue(!reg.isKnownSession(reserved), "'$reserved' must not enter the registry")
          }
          assertEquals(0, factory.built.get(), "a reserved name never reaches the factory at all")
          assertNotNull(reg.acquire("main"), "an ordinary ref still forks")
        }
      }

      test("acquire builds once, opens once, and caches the live host") {
        val opener = Opener()
        val factory = CountingFactory()
        ServeSessionRegistry(open = opener, factory = factory, reaperIntervalMillis = 0).use { reg
          ->
          val first = assertNotNull(reg.acquire("a"))
          val second = assertNotNull(reg.acquire("a"))
          assertSame(first, second, "a resident session returns the same host")
          assertEquals(1, factory.built.get())
          assertEquals(1, opener.opened.get())
          assertEquals(1, reg.activeCount())
          assertEquals(1, reg.residentCount())
        }
      }

      test(
        "shedding under pressure suspends the least recently used, without waiting out the idle window",
      ) {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            // Ten minutes, and never reached in this test. That is the point: a box filling in five
            // minutes is dead long before the idle window would have released anything.
            idleTimeoutMillis = 600_000,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            assertNotNull(reg.acquire("oldest"))
            clock.set(10)
            assertNotNull(reg.acquire("middle"))
            clock.set(20)
            assertNotNull(reg.acquire("newest"))
            assertEquals(3, reg.residentCount())

            // Nothing is idle by the ten-minute rule, so the ordinary sweep frees nothing at all.
            assertEquals(0, reg.suspendIdle(), "no session is idle yet")
            assertEquals(3, reg.residentCount())

            assertEquals(1, reg.shedUnderPressure(), "one host per sweep by default")
            assertEquals(2, reg.residentCount(), "the box gave up a daemon rather than dying")

            // The one it gave up is the least recently touched, not an arbitrary map entry.
            assertNotNull(reg.peekHost("newest"), "the most recently used is kept")
            assertNotNull(reg.peekHost("middle"))
            assertNull(reg.peekHost("oldest"), "the least recently used is shed first")
          }
      }

      test("shedding never takes a leased session, however long it has been idle") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            idleTimeoutMillis = 600_000,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("held"))
            clock.set(10)
            assertNotNull(reg.acquire("free"))

            // `held` is the least recently used, so LRU order would take it first. A lease outranks
            // that: shedding is a memory measure, not a licence to close a connection someone
            // holds.
            assertEquals(1, reg.shedUnderPressure(), "it sheds the unleased one instead")
            assertNotNull(reg.peekHost("held"), "a leased session is never shed")
            assertNull(reg.peekHost("free"))

            lease.close()
            assertEquals(1, reg.shedUnderPressure(), "released, it becomes eligible")
            assertNull(reg.peekHost("held"))
          }
      }

      test("a suspended session resumes from saved state without rebuilding") {
        val clock = AtomicLong(0)
        val opener = Opener()
        val factory = CountingFactory()
        ServeSessionRegistry(
            open = opener,
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val live = assertNotNull(reg.acquire("a"))
            clock.set(200)
            assertEquals(1, reg.suspendIdle(), "the idle daemon is suspended")
            assertEquals(0, reg.residentCount(), "no daemon resident while suspended")
            assertEquals(1, reg.activeCount(), "but the session (its state) is retained")

            val resumed = assertNotNull(reg.acquire("a"))
            assertNotSame(live, resumed, "resume opens a fresh daemon from the saved state")
            assertEquals(1, factory.built.get(), "resume must NOT rebuild")
            assertEquals(2, opener.opened.get(), "resume re-opens from state")
            assertEquals(1, reg.residentCount())
          }
      }

      test("a registered session resumes from its state, never rebuilding") {
        val clock = AtomicLong(0)
        val opener = Opener()
        val factory = CountingFactory()
        ServeSessionRegistry(
            open = opener,
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val eager =
              ServeRenderHost(
                FakeRenderSession(newRenderRoot()),
                listOf(ServePreview(previewId, "Red")),
              )
            reg.register("primary", stateFor("primary"), host = eager)
            assertSame(eager, reg.acquire("primary"), "the eager host is served while resident")

            clock.set(200)
            assertEquals(1, reg.suspendIdle())
            val resumed = assertNotNull(reg.acquire("primary"))
            assertNotSame(eager, resumed)
            assertEquals(
              0,
              factory.built.get(),
              "a registered session is never built by the factory",
            )
            assertEquals(1, opener.opened.get(), "resumed via the opener")
          }
      }

      /**
       * The counterpart to [ServeSessionRegistry.addSuspendListener]: a retirement signal, so
       * holders of last-known snapshots can drop sessions that are gone instead of retaining them
       * forever.
       */
      test("unregister notifies snapshot holders so a retired catalog can be dropped") {
        val retired = mutableListOf<String>()
        ServeSessionRegistry(open = Opener()).use { reg ->
          reg.addUnregisterListener { retired += it }
          reg.register("compose-m3", stateFor("compose-m3"))
          reg.register("wear-m3", stateFor("wear-m3"))

          assertTrue(reg.unregister("compose-m3"), "the registered catalog was retired")
          assertEquals(listOf("compose-m3"), retired, "only the retired catalog is announced")

          // Nothing was removed, so nothing is announced — a holder must not drop a live session's
          // snapshot because somebody asked to retire a name that was never registered.
          assertFalse(reg.unregister("never-published"), "an unknown id retires nothing")
          assertEquals(listOf("compose-m3"), retired, "a no-op retirement announces nothing")
        }
      }

      /**
       * No reader can observe a session detached from its host without its snapshot published:
       * `capture` runs under the registry lock just before the detach, asserted from inside the
       * callback.
       */
      test("a snapshot is captured as part of the detach, not after it") {
        val clock = AtomicLong(0)
        val captured = mutableListOf<String>()
        var attachedAtCapture: Boolean? = null
        ServeSessionRegistry(
            open = Opener(),
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            reg.setSessionSnapshots(
              object : ServeSessionRegistry.SessionSnapshots {
                override fun capture(sessionId: String, host: ServeHost) {
                  captured += sessionId
                  // Still resident here, since the detach hasn't happened yet.
                  attachedAtCapture = reg.peekHost(sessionId) != null
                }

                override fun discard(sessionId: String) {
                  captured -= sessionId
                }
              },
            )
            reg.register("compose-m3", stateFor("compose-m3"))
            assertNotNull(reg.acquire("compose-m3"), "resident before the idle window")

            clock.set(1_000)
            assertEquals(1, reg.suspendIdle(), "the idle session was suspended")
            assertEquals(listOf("compose-m3"), captured, "its snapshot was captured")
            assertEquals(true, attachedAtCapture, "capture ran BEFORE the host was detached")
            assertNull(reg.peekHost("compose-m3"), "and the session is suspended afterwards")
          }
      }

      /**
       * Retirement discards under the same lock, so nothing survives the catalog it belonged to.
       */
      test("retiring a suspended catalog discards its snapshot") {
        val clock = AtomicLong(0)
        val held = mutableSetOf<String>()
        ServeSessionRegistry(
            open = Opener(),
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            reg.setSessionSnapshots(
              object : ServeSessionRegistry.SessionSnapshots {
                override fun capture(sessionId: String, host: ServeHost) {
                  held += sessionId
                }

                override fun discard(sessionId: String) {
                  held -= sessionId
                }
              },
            )
            reg.register("compose-m3", stateFor("compose-m3"))
            reg.acquire("compose-m3")
            clock.set(1_000)
            reg.suspendIdle()
            assertEquals(setOf("compose-m3"), held, "suspended, so its snapshot is held")

            assertTrue(reg.unregister("compose-m3"), "the catalog was retired")
            assertEquals(emptySet(), held, "and its snapshot went with it")
          }
      }

      test("liveSeatWeight surfaces the session state's weight, defaulting to 1") {
        ServeSessionRegistry(open = Opener()).use { reg ->
          val heavy = stateFor("wear-m3").copy(liveSeatWeight = 2)
          reg.register("wear-m3", heavy)
          reg.register("compose-m3", stateFor("compose-m3")) // default weight
          assertEquals(
            2,
            reg.liveSeatWeight("wear-m3"),
            "the Android session's heavier weight is read",
          )
          assertEquals(1, reg.liveSeatWeight("compose-m3"), "a default-weight session reads 1")
          assertEquals(1, reg.liveSeatWeight("unknown"), "an unknown/forked session defaults to 1")
        }
      }

      test("runningDaemons snapshots resident hosts and peekHost never resumes") {
        val clock = AtomicLong(0)
        val opener = Opener()
        ServeSessionRegistry(
            open = opener,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val heavy = stateFor("wear-m3").copy(liveSeatWeight = 2)
            reg.register("wear-m3", heavy)
            reg.register("compose-m3", stateFor("compose-m3"))
            assertNotNull(reg.acquire("wear-m3"))
            assertNotNull(reg.acquire("compose-m3"))

            val running = reg.runningDaemons()
            assertEquals(listOf("compose-m3", "wear-m3"), running.map { it.id }, "id-sorted")
            val wear = running.single { it.id == "wear-m3" }
            assertEquals(2, wear.liveSeatWeight, "the state's live-seat weight is surfaced")
            assertTrue(wear.hasLiveStream, "a daemon-backed host advertises a live stream")
            assertEquals(0L, wear.startedAt, "started-at is stamped when the daemon opens")

            // Suspend, then confirm peek/runningDaemons see it as gone WITHOUT resuming it.
            clock.set(200)
            assertEquals(2, reg.suspendIdle())
            assertNull(reg.peekHost("wear-m3"), "peek returns null for a suspended session")
            assertTrue(
              reg.runningDaemons().isEmpty(),
              "a suspended daemon drops out of runningDaemons",
            )
            assertEquals(2, opener.opened.get(), "peek/runningDaemons never re-opened a daemon")
          }
      }

      test("re-registering a session id closes the replaced host") {
        ServeSessionRegistry(open = Opener()).use { reg ->
          val first = ServeSessionRegistryRecordingHost()
          val second = ServeSessionRegistryRecordingHost()
          reg.register("compose-m3", host = first, pinned = true)
          // A catalog refresh re-registers the same pinned id with a fresh host.
          reg.register("compose-m3", host = second, pinned = true)
          assertTrue(
            first.closed,
            "the replaced host (and its daemon) is closed on re-registration",
          )
          assertTrue(!second.closed, "the newly registered host stays open")
          assertSame(second, reg.acquire("compose-m3"), "the new host is served")
          // Re-registering the SAME instance must NOT close it (idempotent seed).
          reg.register("compose-m3", host = second, pinned = true)
          assertTrue(!second.closed, "re-registering the same host instance does not close it")
        }
      }

      test("background optimization keeps an idle catalog resident until work finishes") {
        val clock = AtomicLong(0)
        val optimizing = AtomicBoolean(true)
        val delegate = ServeSessionRegistryRecordingHost()
        val host =
          object : ServeHost by delegate {
            override val backgroundWorkActive: Boolean
              get() = optimizing.get()
          }
        ServeSessionRegistry(
            open = { null },
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { registry ->
            registry.register("catalog", stateFor("catalog"), host = host)
            clock.set(200)
            assertEquals(
              0,
              registry.suspendIdle(),
              "background cache fill keeps its daemon resident",
            )
            assertEquals(false, delegate.closed)

            optimizing.set(false)
            assertEquals(1, registry.suspendIdle(), "the daemon may suspend after optimization")
            assertTrue(delegate.closed)
          }
      }

      test("an unfinished optimizer no longer pins its daemon and is resumed when a lane is free") {
        val clock = AtomicLong(0)
        val work = ServeBackgroundWork(clock = clock::get)
        val cache = CatalogThemeCache().apply { configureTargets(listOf("preview|dark")) }
        val opener = Opener()
        ServeSessionRegistry(
            open = opener,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { registry ->
            registry.register(
              "catalog",
              stateFor("catalog").copy(catalogThemeCache = cache, backgroundWork = work),
              host = opener(stateFor("catalog")),
            )
            clock.set(200)
            // A parked pass holds no lane, so `backgroundWorkActive` is false and the daemon is
            // reclaimable even with targets left.
            assertEquals(1, registry.suspendIdle(), "a parked optimizer does not pin its daemon")
            assertEquals(
              1,
              work.optimizerAdmissionSnapshot().hostSuspensions,
              "the suspension is counted against the optimizer, not lost as an ordinary idle reap",
            )

            val openedBefore = opener.opened.get()
            assertEquals(
              1,
              registry.resumeIdleOptimizers(),
              "an unfinished catalog is brought back",
            )
            assertEquals(openedBefore + 1, opener.opened.get(), "the host was actually reopened")
            assertEquals(1, work.optimizerAdmissionSnapshot().hostResumes)

            // Resuming stamps the session's own idle clock, not the whole-server one the quiet gate
            // reads: a resume that reported the box as busy would refuse the turn it exists to
            // take.
            assertNotNull(registry.idleMillis(), "the resume did not make the server look busy")
            assertEquals(
              0,
              registry.suspendIdle(),
              "the resumed host gets its idle window to work in",
            )
          }
      }

      /**
       * A catalog marked for regeneration is work: `fullyOptimized` still reads true for it, so the
       * resume filter must also check for queued dirty work.
       */
      test("a catalog marked for regeneration is resumed even though every target is warm") {
        val root = java.nio.file.Files.createTempDirectory("registry-dirty").toFile()
        root.deleteOnExit()
        val fp = "f".repeat(64)
        val generation =
          assertNotNull(
            ThemeCacheStore(root, graceMillis = 0)
              .open(
                "marked",
                fp,
                GenerationInputs(
                  system = "marked",
                  fingerprint = fp,
                  toolVersion = "1.14.0",
                  variant = "desktop",
                  renderConfig = "density=2",
                ),
              ),
          )
        val clock = AtomicLong(0)
        val work = ServeBackgroundWork(clock = clock::get)
        val cache =
          CatalogThemeCache(persistence = generation).apply {
            configureTargets(listOf("preview|dark"))
            put("preview|dark", ByteArray(4))
          }
        assertTrue(cache.snapshot().fullyOptimized, "every target is warm")

        val opener = Opener()
        ServeSessionRegistry(
            open = opener,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { registry ->
            registry.register(
              "marked",
              stateFor("marked").copy(catalogThemeCache = cache, backgroundWork = work),
              host = opener(stateFor("marked")),
            )
            clock.set(200)
            assertEquals(1, registry.suspendIdle())
            assertEquals(0, registry.resumeIdleOptimizers(), "warm and converged: nothing to do")

            assertEquals(1, cache.markPersistedDirty(), "the operator's regenerate")
            val openedBefore = opener.opened.get()
            assertEquals(
              1,
              registry.resumeIdleOptimizers(),
              "and now there is work, so the suspended catalog comes back to do it",
            )
            assertEquals(openedBefore + 1, opener.opened.get())
          }
      }

      test("a fully optimized or lane-starved catalog is not resumed") {
        val clock = AtomicLong(0)
        val work = ServeBackgroundWork(clock = clock::get)
        val unfinished = CatalogThemeCache().apply { configureTargets(listOf("preview|dark")) }
        val finished =
          CatalogThemeCache().apply {
            configureTargets(listOf("preview|dark"))
            put("preview|dark", ByteArray(4))
          }
        val opener = Opener()
        ServeSessionRegistry(
            open = opener,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { registry ->
            registry.register(
              "done",
              stateFor("done").copy(catalogThemeCache = finished, backgroundWork = work),
              host = opener(stateFor("done")),
            )
            registry.register(
              "todo",
              stateFor("todo").copy(catalogThemeCache = unfinished, backgroundWork = work),
              host = opener(stateFor("todo")),
            )
            clock.set(200)
            assertEquals(2, registry.suspendIdle())

            // No lane to give: resuming here would pay a cold daemon to stand at the door, which is
            // the residency the suspension just reclaimed.
            work.pauseOptimizers(10_000, "test")
            assertEquals(0, work.optimizerResumeSlots())
            assertEquals(0, registry.resumeIdleOptimizers(), "no lane free, so nothing is resumed")

            work.resumeOptimizers()
            val openedBefore = opener.opened.get()
            assertEquals(
              1,
              registry.resumeIdleOptimizers(),
              "only the unfinished catalog comes back",
            )
            assertEquals(openedBefore + 1, opener.opened.get())
          }
      }

      test("parked catalogs rotate rather than waiting for an incumbent to finish") {
        val clock = AtomicLong(0)
        // One lane: without the challenger slot the incumbent (which re-queues instantly) would
        // hold it
        // forever. The +1 breaks that starvation.
        val work = ServeBackgroundWork(maxConcurrentOptimizers = 1, clock = clock::get)
        val reopened = java.util.Collections.synchronizedList(mutableListOf<String>())
        val opener = Opener()
        val recording: (ServeSessionState) -> ServeRenderHost? = { state ->
          reopened += state.label
          opener(state)
        }
        val ids = listOf("alpha", "beta", "gamma")
        ServeSessionRegistry(
            open = recording,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { registry ->
            ids.forEach { id ->
              val cache = CatalogThemeCache().apply { configureTargets(listOf("$id|dark")) }
              registry.register(
                id,
                stateFor(id).copy(catalogThemeCache = cache, backgroundWork = work),
                host = opener(stateFor(id)),
              )
            }
            clock.set(1_000)
            assertEquals(3, registry.suspendIdle(), "all three park while none holds a lane")

            // One lane and nothing queued: the budget is 1 + 1 = 2 — the lane, plus a challenger
            // standing at the door so admission's fairness has someone to hand the next lane to.
            assertEquals(2, work.optimizerResumeSlots())
            reopened.clear()
            assertEquals(
              2,
              registry.resumeIdleOptimizers(),
              "a lane holder AND a challenger come back",
            )
            val firstRound = reopened.toList()
            assertEquals(2, firstRound.size)

            // The third isn't stranded: ordering is by suspension time, so the longest-parked
            // catalog
            // goes first.
            clock.set(2_000)
            assertEquals(2, registry.suspendIdle())
            reopened.clear()
            assertTrue(registry.resumeIdleOptimizers() > 0)
            assertEquals(
              ids.single { it !in firstRound },
              reopened.first(),
              "the rotation reaches the catalog that has waited longest, not the one just parked",
            )
          }
      }

      test("a leased session is not suspended until the lease closes") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("a"))
            clock.set(10_000)
            assertEquals(0, reg.suspendIdle(), "an open lease keeps the daemon resident")
            lease.close()
            clock.set(20_000)
            assertEquals(1, reg.suspendIdle(), "after the lease closes the idle daemon suspends")
          }
      }

      test("a session with live watchers is not suspended") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(streaming = true),
            factory = CountingFactory(),
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val host = assertNotNull(reg.acquire("a"))
            val handle =
              assertNotNull(host.subscribeStream(previewId, PreviewOverrides(), null, null) {})
            clock.set(10_000)
            assertEquals(0, reg.suspendIdle(), "a host with a live watcher must stay resident")
            handle.close()
            assertEquals(1, reg.suspendIdle(), "once the watcher leaves it can suspend")
          }
      }

      test("acquire returns null when the factory cannot create the session") {
        ServeSessionRegistry(open = Opener(), factory = CountingFactory(), reaperIntervalMillis = 0)
          .use { reg ->
            assertNull(reg.acquire("missing"))
            assertEquals(0, reg.activeCount())
          }
      }

      test("idleMillis is null while leased and grows from the last activity otherwise") {
        val clock = AtomicLong(1_000)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("a"))
            clock.set(5_000)
            assertNull(reg.idleMillis(), "an open lease means the server is busy, not idle")

            lease.close() // records activity at t=5_000
            clock.set(8_500)
            assertEquals(
              3_500L,
              reg.idleMillis(),
              "idle counts from the last activity once unleased",
            )
          }
      }

      /**
       * Busy answers name their holders: a null [ServeSessionRegistry.idleMillis] stands the
       * optimizer down and holds the `--exit-when-idle` watchdog, and leaked leases happen, so
       * `/status.json` shows who.
       */
      test("leasedSessions names exactly the holders that make the server read busy") {
        ServeSessionRegistry(open = Opener(), factory = CountingFactory(), reaperIntervalMillis = 0)
          .use { reg ->
            assertEquals(emptyList(), reg.leasedSessions())

            val b = assertNotNull(reg.lease("b"))
            val a = assertNotNull(reg.lease("a"))
            assertEquals(listOf("a", "b"), reg.leasedSessions(), "sorted, so a diff is stable")
            assertEquals(
              listOf("a", "b"),
              reg.busyLeasedSessions(),
              "and while the holders are fresh they are also the busy set",
            )
            assertNull(reg.idleMillis(), "which is precisely why the clock reads busy")

            a.close()
            assertEquals(listOf("b"), reg.leasedSessions())

            b.close()
            assertEquals(emptyList(), reg.leasedSessions())
            assertNotNull(reg.idleMillis(), "the clock runs again once the last lease is released")
          }
      }

      /**
       * A viewer WebSocket holds a lease for its whole life, which used to pin the idle clock at
       * null for any open tab. Connection leases now age out when quiet.
       */
      test("a lease stops suppressing the idle clock once its holder goes quiet") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
            leaseBusyMillis = 30_000,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("a", connection = true))

            clock.set(29_999)
            assertNull(
              reg.idleMillis(),
              "still busy inside the window — a visitor may be mid-browse",
            )

            clock.set(30_000)
            assertEquals(
              30_000L,
              reg.idleMillis(),
              "quiet for the window: the clock runs again with the socket still open",
            )
            assertNull(
              reg.connectionIdleMillis(),
              "but the connection is still live, so exit-when-idle must not fire",
            )
            assertEquals(
              listOf("a"),
              reg.leasedSessions(),
              "and the session is still held resident",
            )
            assertEquals(emptyList(), reg.busyLeasedSessions(), "just not by anyone doing anything")

            // A client message on the socket is what real use looks like from here.
            clock.set(45_000)
            lease.touch()
            assertNull(reg.idleMillis(), "activity re-arms it without needing a new lease")

            clock.set(80_000)
            assertEquals(
              35_000L,
              reg.idleMillis(),
              "and it counts from that activity, not the lease",
            )
          }
      }

      /**
       * Ageing applies to connection holds only: request leases can run long (cold renders,
       * bundles), and ageing them would start background work against the foreground request.
       */
      test("a request-scoped lease stays busy however long the request runs") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
            leaseBusyMillis = 30_000,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("a")) // the default: a request-scoped hold

            clock.set(10 * 60_000) // ten minutes into a cold render, and it never touched
            assertNull(
              reg.idleMillis(),
              "a request in flight is busy until it is done, not for 30s",
            )
            assertEquals(listOf("a"), reg.busyLeasedSessions())

            lease.close()
            clock.set(10 * 60_000 + 5_000)
            assertEquals(5_000L, reg.idleMillis(), "and the clock starts from its release")
          }
      }

      /**
       * A quiet connection lease must not un-busy a concurrent request; the counts are separate.
       */
      test("a quiet connection lease does not mask a concurrent request lease") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
            leaseBusyMillis = 30_000,
            clock = clock::get,
          )
          .use { reg ->
            val socket = assertNotNull(reg.lease("a", connection = true))
            val request = assertNotNull(reg.lease("a"))

            clock.set(120_000)
            assertNull(reg.idleMillis(), "the request is still in flight")

            request.close()
            clock.set(180_000)
            assertEquals(
              60_000L,
              reg.idleMillis(),
              "once it lands, the quiet socket does not hold on",
            )
            socket.close()
          }
      }

      /**
       * `touch` from a socket loop can outlive the lease's `finally`; touching a released lease
       * must not resurrect it.
       */
      test("touching a closed lease does nothing") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
            leaseBusyMillis = 30_000,
            clock = clock::get,
          )
          .use { reg ->
            val lease = assertNotNull(reg.lease("a", connection = true))
            lease.close()
            clock.set(60_000)
            lease.touch()
            assertEquals(60_000L, reg.idleMillis(), "still counted from the release, not the touch")
            assertEquals(emptyList(), reg.leasedSessions())
          }
      }

      /**
       * The busy window must sit below both the optimizer's cold-entry window and the page's
       * presence heartbeat, or a held lease still blocks the gate.
       */
      test("the lease busy window fits inside the optimizer gate and the presence heartbeat") {
        assertTrue(
          ServeSessionRegistry.DEFAULT_LEASE_BUSY_MILLIS <
            ServeCatalogLiveHost.themeOptimizationIdleMillisDefault(),
          "a lease must go quiet before the gate's own window elapses",
        )
        assertTrue(
          ServeSessionRegistry.DEFAULT_LEASE_BUSY_MILLIS <
            ServeWeb.PRESENCE_INTERVAL_SECONDS * 1_000L,
          "or the heartbeat alone would keep every open tab busy forever",
        )
      }

      /** The GC must discard snapshots too, or every reclaimed revision host would leak one. */
      test("reclaiming a forked session discards its snapshot") {
        val clock = AtomicLong(0)
        val held = mutableSetOf<String>()
        val factory = ServeSessionFactory { id -> stateFor(id) }
        ServeSessionRegistry(
            open = Opener(),
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            suspendedGcTimeoutMillis = 1_000,
            clock = clock::get,
          )
          .use { reg ->
            reg.setSessionSnapshots(
              object : ServeSessionRegistry.SessionSnapshots {
                override fun capture(sessionId: String, host: ServeHost) {
                  held += sessionId
                }

                override fun discard(sessionId: String) {
                  held -= sessionId
                }
              },
            )
            assertNotNull(reg.acquire("rev1"))
            clock.set(200)
            assertEquals(1, reg.suspendIdle())
            assertEquals(setOf("rev1"), held, "suspended, so a snapshot is held for it")

            clock.set(1_500)
            assertEquals(1, reg.reclaimIdleForked(), "past the GC window → reclaimed")
            assertEquals(emptySet(), held, "and the GC discarded its snapshot with it")
          }
      }

      test("a long-idle suspended forked session is reclaimed and its worktree pruned") {
        val clock = AtomicLong(0)
        val reclaimed = mutableListOf<String>()
        val factory = ServeSessionFactory { id -> stateFor(id).copy(reclaim = { reclaimed += id }) }
        ServeSessionRegistry(
            open = Opener(),
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            suspendedGcTimeoutMillis = 1_000,
            clock = clock::get,
          )
          .use { reg ->
            assertNotNull(reg.acquire("rev1")) // fork + open at t=0
            clock.set(200)
            assertEquals(1, reg.suspendIdle(), "idle past the suspend window → daemon released")
            assertEquals(0, reg.reclaimIdleForked(), "still inside the GC window → not reclaimed")
            assertEquals(1, reg.activeCount(), "state retained while inside the GC window")

            clock.set(1_500)
            assertEquals(1, reg.reclaimIdleForked(), "past the GC window → reclaimed")
            assertEquals(0, reg.activeCount(), "the forked session is removed entirely")
            assertEquals(listOf("rev1"), reclaimed, "its worktree reclaim hook ran exactly once")
          }
      }

      test("a resident forked session is never reclaimed") {
        val clock = AtomicLong(0)
        val reclaimed = mutableListOf<String>()
        val factory = ServeSessionFactory { id -> stateFor(id).copy(reclaim = { reclaimed += id }) }
        ServeSessionRegistry(
            open = Opener(),
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            suspendedGcTimeoutMillis = 1_000,
            clock = clock::get,
          )
          .use { reg ->
            assertNotNull(reg.acquire("rev1"))
            clock.set(10_000) // long idle, but never suspended (host still resident)
            assertEquals(
              0,
              reg.reclaimIdleForked(),
              "a live host is suspended before it can be GC'd",
            )
            assertEquals(1, reg.activeCount())
            assertTrue(reclaimed.isEmpty())
          }
      }

      test("a registered session is never reclaimed even when long-idle and suspended") {
        val clock = AtomicLong(0)
        ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            suspendedGcTimeoutMillis = 1_000,
            clock = clock::get,
          )
          .use { reg ->
            val eager =
              ServeRenderHost(
                FakeRenderSession(newRenderRoot()),
                listOf(ServePreview(previewId, "Red")),
              )
            reg.register("primary", stateFor("primary"), host = eager)
            clock.set(200)
            assertEquals(1, reg.suspendIdle(), "a registered session still suspends its daemon")
            clock.set(10_000)
            assertEquals(0, reg.reclaimIdleForked(), "but a registered session is never removed")
            assertEquals(1, reg.activeCount(), "so it stays permanently resumable")
          }
      }

      test("the GC is disabled when the timeout is non-positive") {
        val clock = AtomicLong(0)
        val factory = ServeSessionFactory { id -> stateFor(id).copy(reclaim = {}) }
        ServeSessionRegistry(
            open = Opener(),
            factory = factory,
            idleTimeoutMillis = 100,
            reaperIntervalMillis = 0,
            suspendedGcTimeoutMillis = 0,
            clock = clock::get,
          )
          .use { reg ->
            assertNotNull(reg.acquire("rev1"))
            clock.set(200)
            reg.suspendIdle()
            clock.set(1_000_000)
            assertEquals(0, reg.reclaimIdleForked(), "GC off → nothing reclaimed however idle")
            assertEquals(1, reg.activeCount())
          }
      }

      test("close releases every resident host and rejects further acquire") {
        val reg =
          ServeSessionRegistry(
            open = Opener(),
            factory = CountingFactory(),
            reaperIntervalMillis = 0,
          )
        reg.acquire("a")
        reg.acquire("b")
        assertEquals(2, reg.residentCount())
        reg.close()
        assertEquals(0, reg.activeCount())
        assertTrue(runCatching { reg.acquire("c") }.isFailure, "a closed registry rejects acquire")
      }
    }
}

/** Minimal [ServeHost] that only records whether it was closed. */
private class ServeSessionRegistryRecordingHost : ServeHost {
  var closed = false
    private set

  override val previews: List<ServePreview> = emptyList()
  override val label: String = "recording"

  override fun render(previewId: String, overrides: PreviewOverrides): RenderOutcome =
    RenderOutcome.NotFound

  override fun subscribeStream(
    previewId: String,
    overrides: PreviewOverrides,
    codec: ee.schimke.composeai.daemon.protocol.StreamCodec?,
    maxFps: Int?,
    onUnavailable: ((String) -> Unit)?,
    onFrame: (ee.schimke.composeai.daemon.protocol.StreamFrameParams) -> Unit,
  ): StreamHandle? = null

  override fun activeStreamCount(): Int = 0

  override fun close() {
    closed = true
  }
}

private val previewId = "com.example.Red"

private fun newRenderRoot(): File =
  java.nio.file.Files.createTempDirectory("serve-registry").toFile().also { it.deleteOnExit() }

private fun stateFor(label: String): ServeSessionState =
  ServeSessionState(
    descriptor = File("daemon-launch.json"),
    workspaceRoot = newRenderRoot(),
    workspaceName = "w",
    previews = listOf(ServePreview(previewId, "Red")),
    label = label,
  )
