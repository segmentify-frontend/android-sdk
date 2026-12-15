package com.segmentify.segmentifyandroidsdk.network

import android.content.Context
import android.net.ConnectivityManager
import com.segmentify.segmentifyandroidsdk.SegmentifyManager
import com.segmentify.segmentifyandroidsdk.network.Factories.EventFactory
import com.segmentify.segmentifyandroidsdk.network.Factories.PushFactory
import com.segmentify.segmentifyandroidsdk.network.Factories.UserSessionFactory
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.segmentify.segmentifyandroidsdk.utils.SegmentifyLogger
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit


object ConnectionManager {
    private val timeoutInterval = 60
    private var userSessionFactory: UserSessionFactory
    private var eventFactory: EventFactory
    private lateinit var pushFactory: PushFactory
    private val client: OkHttpClient
    // Shared Gson for request bodies (fills userId/sessionId of SegmentifyObject)
    internal val gson: Gson = GsonBuilder()
            .registerTypeAdapterFactory(SegmentifyObjectAdapterFactory())
            .create()

    init {
        HttpLogging.update()

        val httpClient = OkHttpClient.Builder()

        httpClient.addInterceptor(HttpLogging.interceptor)

        // Common headers, as on master. The apiKey is a query parameter of each call (EventFactory, PushFactory).
        httpClient.addInterceptor(Interceptor { chain ->
            val builder = chain.request().newBuilder()
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
            SegmentifyManager.configModel.subDomain?.let { builder.header("Origin", it) }
            chain.proceed(builder.build())
        })
        httpClient.connectTimeout(timeoutInterval.toLong(), TimeUnit.SECONDS)
        httpClient.readTimeout(timeoutInterval.toLong(), TimeUnit.SECONDS)

        client = httpClient.build()
        val keyService = Retrofit.Builder()
                .baseUrl(SegmentifyManager.clientPreferences?.getApiUrl())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .client(client)
                .build()

        userSessionFactory = keyService.create(UserSessionFactory::class.java)

        val eventService = Retrofit.Builder()
                .baseUrl(SegmentifyManager.clientPreferences?.getApiUrl())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .client(client)
                .build()

        eventFactory = eventService.create(EventFactory::class.java)

        if (SegmentifyManager.configModel?.dataCenterUrlPush != null) {
            val pushService = Retrofit.Builder()
                    .baseUrl(SegmentifyManager.configModel?.dataCenterUrlPush)
                    .addConverterFactory(GsonConverterFactory.create(gson))
                    .client(client)
                    .build()

            pushFactory = pushService.create(PushFactory::class.java)
        }
    }

    /**
     * The configured apiKey, or null (logged) when config() has not set one: the
     * request is then not sent, instead of failing on a null apiKey.
     */
    internal fun apiKeyOrLog(): String? {
        val apiKey = SegmentifyManager.configModel.apiKey
        if (apiKey.isNullOrBlank()) {
            SegmentifyLogger.printErrorLog(NOT_CONFIGURED)
            return null
        }
        return apiKey
    }

    internal const val NOT_CONFIGURED = "Request not sent: SegmentifyManager.config must be called with an apiKey first"

    fun getUserSessionFactory(): UserSessionFactory {
        return userSessionFactory
    }

    fun getEventFactory(): EventFactory {
        return eventFactory
    }

    fun getPushFactory(): PushFactory {
        return pushFactory
    }

    fun rebuildServices() {
        val eventService = Retrofit.Builder()
                .baseUrl(SegmentifyManager.clientPreferences?.getApiUrl())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .client(client)
                .build()
        eventFactory = eventService.create(EventFactory::class.java)

        if (SegmentifyManager.configModel?.dataCenterUrlPush != null) {
            val pushService = Retrofit.Builder()
                    .baseUrl(SegmentifyManager.configModel?.dataCenterUrlPush)
                    .addConverterFactory(GsonConverterFactory.create(gson))
                    .client(client)
                    .build()
            pushFactory = pushService.create(PushFactory::class.java)
        }
    }

    fun getSyncClient(): OkHttpClient {
        return client
    }

    fun isOnline(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val netInfo = connectivityManager.activeNetworkInfo
        return netInfo != null && netInfo.isConnected
    }
}
