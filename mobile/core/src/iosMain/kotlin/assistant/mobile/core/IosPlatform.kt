package assistant.mobile.core

import androidx.room.Room
import assistant.mobile.core.journal.JournalDatabase
import assistant.mobile.core.journal.buildJournalDatabase
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.darwin.Darwin

/** The iOS host supplies an app-private, backup-excluded Application Support path. */
fun openIosJournal(path: String): JournalDatabase {
    require(path.startsWith("/") && !path.endsWith("/"))
    return buildJournalDatabase(Room.databaseBuilder<JournalDatabase>(name = path))
}

/** Native sessions are bound to an explicit origin and never share WebKit cookie storage. */
fun iosHttpEngine(): HttpClientEngine = Darwin.create {
    configureSession {
        HTTPCookieStorage = null
        HTTPShouldSetCookies = false
        URLCache = null
    }
}
