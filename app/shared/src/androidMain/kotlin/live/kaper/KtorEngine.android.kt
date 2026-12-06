package live.kaper

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.cio.CIO

actual fun ktorEngine(): HttpClientEngineFactory<*> = CIO
