package cz.cvut.fit.calltracker.core.di

import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import cz.cvut.fit.calltracker.core.timesmith.api.TimesmithApiDescription
import cz.cvut.fit.calltracker.core.timesmith.auth.TimesmithAccessTokenProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object TimesmithNetworkModule {

    private const val TIMESMITH_BASE_URL = "https://app.timesmith.app/"
    private const val TAG = "TimesmithHttp"

    @Provides
    @Singleton
    fun provideGson(): Gson {
        return GsonBuilder().create()
    }

    @Provides
    @Singleton
    fun provideTimesmithAuthInterceptor(
        tokenProvider: TimesmithAccessTokenProvider
    ): Interceptor {
        return Interceptor { chain ->
            val token = tokenProvider.getAccessToken()

            val request = if (token.isNullOrBlank()) {
                chain.request()
            } else {
                chain.request()
                    .newBuilder()
                    .addHeader("Authorization", "Bearer $token")
                    .build()
            }

            Log.d(TAG, "➡️ REQUEST ${request.method} ${request.url}")
            request.headers.forEach {
                Log.d(TAG, "HEADER ${it.first}: ${it.second}")
            }

            val response = chain.proceed(request)

            Log.d(TAG, "⬅️ RESPONSE ${response.code} ${response.request.url}")

            response
        }
    }

    @Provides
    @Singleton
    fun provideTimesmithLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor { message ->
            if (
                message.startsWith("{") ||
                message.startsWith("[") ||
                message.contains("tag") ||
                message.contains("project") ||
                message.contains("id") ||
                message.contains("time-entries")
            ) {
                Log.d(TAG, message)
            }
        }.apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
    }

    @Provides
    @Singleton
    fun provideTimesmithOkHttpClient(
        authInterceptor: Interceptor,
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(loggingInterceptor)
            .build()
    }

    @Provides
    @Singleton
    fun provideTimesmithRetrofit(
        okHttpClient: OkHttpClient,
        gson: Gson
    ): Retrofit {
        return Retrofit.Builder()
            .baseUrl(TIMESMITH_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideTimesmithApi(
        retrofit: Retrofit
    ): TimesmithApiDescription {
        return retrofit.create(TimesmithApiDescription::class.java)
    }
}