package com.jmmunoz.theblock.core.di

import android.content.Context
import com.jmmunoz.theblock.core.clock.Clock
import com.jmmunoz.theblock.data.remote.AuctionApi
import com.jmmunoz.theblock.data.remote.FakeAuctionApi
import com.jmmunoz.theblock.data.repository.AuctionRepository
import com.jmmunoz.theblock.data.repository.DefaultAuctionRepository
import com.jmmunoz.theblock.domain.bidding.BidValidator
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    abstract fun bindAuctionRepository(impl: DefaultAuctionRepository): AuctionRepository

    companion object {
        /** Swap this binding for a Retrofit implementation; nothing above the repository changes. */
        @Provides
        @Singleton
        fun provideAuctionApi(
            @ApplicationContext context: Context,
            clock: Clock,
            validator: BidValidator,
            @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
        ): AuctionApi = FakeAuctionApi(
            readSeedJson = {
                withContext(Dispatchers.IO) {
                    context.assets.open("vehicles.json").bufferedReader().use { it.readText() }
                }
            },
            clock = clock,
            validator = validator,
            defaultDispatcher = defaultDispatcher,
        )
    }
}
