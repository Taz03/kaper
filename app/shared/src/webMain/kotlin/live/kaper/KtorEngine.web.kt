package live.kaper

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.js.Js

actual fun ktorEngine(): HttpClientEngineFactory<*> = Js
