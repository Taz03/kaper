package live.kaper

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin

actual fun ktorEngine(): HttpClientEngineFactory<*> = Darwin
