package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.AccountRepository
import dev.neoneon.btlb.core.data.credentials.CredentialStore
import dev.neoneon.btlb.core.data.database.AccountDao
import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.paper.PaperGateway
import java.time.Clock
import kotlin.random.Random

/**
 * An [AccountRepository] for tests: fakes for what isn't given, the names of
 * [TestData.suggestedName] and avatars picked with a fixed seed, so tests see the same ones every
 * run.
 */
fun testAccountRepository(
    accountDao: AccountDao,
    paperGateway: PaperGateway = FakePaperGateway(),
    credentialStore: CredentialStore = FakeCredentialStore(),
    clock: Clock = Clock.systemDefaultZone(),
    updateDates: AccountUpdateDates = FakeAccountUpdateDates(),
    random: Random = Random(seed = 4),
): AccountRepository = AccountRepository(
    accountDao = accountDao,
    paperGateway = paperGateway,
    credentialStore = credentialStore,
    updateDates = updateDates,
    suggestedName = TestData::suggestedName,
    clock = clock,
    random = random,
)
