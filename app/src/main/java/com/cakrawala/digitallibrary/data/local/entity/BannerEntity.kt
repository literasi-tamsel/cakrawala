package com.cakrawala.digitallibrary.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cakrawala.digitallibrary.Banner
import com.cakrawala.digitallibrary.R

@Entity(tableName = "banners")
data class BannerEntity(
    @PrimaryKey
    val id: Int,
    val title: String,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val imageRes: Int = 0
)

fun BannerEntity.toBanner(): Banner = Banner(
    id = id,
    title = title,
    subtitle = subtitle,
    imageUrl = imageUrl,
    imageRes = if (imageRes != 0) imageRes else R.drawable.banner1
)

fun Banner.toEntity(): BannerEntity = BannerEntity(
    id = id,
    title = title,
    subtitle = subtitle,
    imageUrl = imageUrl,
    imageRes = imageRes
)
