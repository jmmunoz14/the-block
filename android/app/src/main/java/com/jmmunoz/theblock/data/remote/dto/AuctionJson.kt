package com.jmmunoz.theblock.data.remote.dto

import kotlinx.serialization.json.Json

/** Shared so tests decode the dataset with exactly the configuration the app uses. */
val AuctionJson: Json = Json { ignoreUnknownKeys = true }
