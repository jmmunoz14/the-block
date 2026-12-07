package com.jmmunoz.theblock.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * What the auction API returns for a lot: the vehicle record (with its live
 * `current_bid` and `bid_count`) plus the server-owned auction fields.
 */
@Serializable
data class AuctionLotDto(
    val vehicle: VehicleDto,
    /** ISO-8601 instant, e.g. `2026-12-06T12:10:00Z`. */
    @SerialName("ends_at") val endsAt: String,
    val sold: Boolean,
    val version: Long,
)
