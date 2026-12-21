package com.kimhyeonsu.invenreader.reader

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.util.concurrent.TimeUnit

/**
 * 인벤 서버에 보내는 모든 요청이 공유하는 설정. 브라우저로 위장하지 않고 앱을
 * 식별할 수 있는 User-Agent를 쓰고, 요청 사이 최소 간격을 둬서 서버 부담을 줄인다
 * (설계서 5.2·9.3, README "이용 안내" 참고).
 */
object NetworkClient {
    const val APP_USER_AGENT = "InvenReaderApp/1.0 (+https://github.com/waniln/InvenReader)"

    val shared: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .addInterceptor(UserAgentInterceptor)
        .addInterceptor(MinIntervalInterceptor(minIntervalMillis = 2000))
        .build()

    private object UserAgentInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request().newBuilder()
                .header("User-Agent", APP_USER_AGENT)
                .build()
            return chain.proceed(request)
        }
    }

    private class MinIntervalInterceptor(private val minIntervalMillis: Long) : Interceptor {
        private val lock = Any()
        private var lastRequestAt = 0L

        override fun intercept(chain: Interceptor.Chain): Response {
            synchronized(lock) {
                val waitMillis = minIntervalMillis - (System.currentTimeMillis() - lastRequestAt)
                if (waitMillis > 0) {
                    Thread.sleep(waitMillis)
                }
                lastRequestAt = System.currentTimeMillis()
            }
            return chain.proceed(chain.request())
        }
    }
}
