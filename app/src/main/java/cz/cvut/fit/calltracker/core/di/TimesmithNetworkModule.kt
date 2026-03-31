package cz.cvut.fit.calltracker.core.di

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
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object TimesmithNetworkModule {

    private const val TIMESMITH_BASE_URL = "https://app.timesmith.app/"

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

            chain.proceed(request)
        }
    }

    @Provides
    @Singleton
    fun provideTimesmithOkHttpClient(
        authInterceptor: Interceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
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
