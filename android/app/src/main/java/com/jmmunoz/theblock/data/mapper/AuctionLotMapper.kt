package com.jmmunoz.theblock.data.mapper

import com.jmmunoz.theblock.data.remote.dto.AuctionLotDto
import com.jmmunoz.theblock.data.remote.dto.VehicleDto
import com.jmmunoz.theblock.domain.model.Auction
import com.jmmunoz.theblock.domain.model.AuctionLot
import com.jmmunoz.theblock.domain.model.AuctionStatus
import com.jmmunoz.theblock.domain.model.TitleStatus
import com.jmmunoz.theblock.domain.model.Vehicle
import java.net.URI
import java.net.URISyntaxException
import java.time.Instant

fun AuctionLotDto.toDomain(): AuctionLot = AuctionLot(vehicle = vehicle.toVehicle(), auction = toAuction())

/** Status is Open or Sold here; the repository derives Expired from the clock. */
fun AuctionLotDto.toAuction(): Auction = Auction(
    startingBid = vehicle.startingBid,
    currentBid = vehicle.currentBid,
    bidCount = vehicle.bidCount,
    reservePrice = vehicle.reservePrice,
    buyNowPrice = vehicle.buyNowPrice,
    endsAt = Instant.parse(endsAt),
    status = if (sold) AuctionStatus.Sold else AuctionStatus.Open,
    version = version,
)

fun VehicleDto.toVehicle(): Vehicle = Vehicle(
    id = id,
    lot = lot,
    vin = vin,
    year = year,
    make = make,
    model = model,
    trim = trim,
    bodyStyle = bodyStyle,
    exteriorColor = exteriorColor,
    interiorColor = interiorColor,
    engine = engine,
    transmission = transmission,
    drivetrain = drivetrain,
    fuelType = fuelType,
    odometerKm = odometerKm,
    conditionGrade = conditionGrade,
    conditionReport = conditionReport,
    damageNotes = damageNotes,
    titleStatus = titleStatusOf(titleStatus),
    city = city,
    province = province,
    sellingDealership = sellingDealership,
    imageUrls = images.map(::toPngImageUrl),
)

internal fun titleStatusOf(raw: String): TitleStatus = when (raw.lowercase()) {
    "clean" -> TitleStatus.Clean
    "rebuilt" -> TitleStatus.Rebuilt
    "salvage" -> TitleStatus.Salvage
    else -> TitleStatus.Unknown
}

private const val PLACEHOLDER_HOST = "placehold.co"
private val PLACEHOLDER_FORMATS = setOf("svg", "png", "jpg", "jpeg", "gif", "webp", "avif")

/**
 * placehold.co serves SVG unless the URL names a format, and Coil can't decode SVG
 * without an extra dependency (D16). Adds `/png` to placeholder URLs that name none.
 */
internal fun toPngImageUrl(url: String): String {
    // java.net.URI rather than android.net.Uri, which is a stub in JVM unit tests.
    val uri = try {
        URI(url)
    } catch (_: URISyntaxException) {
        return url
    }
    val path = uri.rawPath
    if (uri.host != PLACEHOLDER_HOST || path.isNullOrEmpty()) return url

    val lastSegment = path.substringAfterLast('/')
    if (lastSegment.lowercase() in PLACEHOLDER_FORMATS || '.' in lastSegment) return url

    return buildString {
        append(uri.scheme).append("://").append(uri.rawAuthority)
        append(path.trimEnd('/')).append("/png")
        uri.rawQuery?.let { append('?').append(it) }
        uri.rawFragment?.let { append('#').append(it) }
    }
}
