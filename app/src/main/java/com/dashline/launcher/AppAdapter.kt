// Copyright (C) 2026 Metehan Kaygısız
// SPDX-License-Identifier: GPL-3.0-only

package com.dashline.launcher

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.dashline.launcher.databinding.ItemAppBinding

class AppAdapter(
    private var apps: List<AppInfo>,
    private val onClick: (AppInfo) -> Unit,
    private val onLongClick: ((AppInfo) -> Unit)? = null,
    private val itemWidthDp: Int = 0
) : RecyclerView.Adapter<AppAdapter.AppViewHolder>() {

    inner class AppViewHolder(val binding: ItemAppBinding) :
        RecyclerView.ViewHolder(binding.root)

    fun update(newApps: List<AppInfo>) {
        apps = newApps
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder {
        val binding = ItemAppBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        if (itemWidthDp > 0) {
            val px = (itemWidthDp * parent.resources.displayMetrics.density).toInt()
            binding.root.layoutParams =
                ViewGroup.LayoutParams(px, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return AppViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AppViewHolder, position: Int) {
        val app = apps[position]
        val icon = app.icon

        val width = icon.intrinsicWidth
        val height = icon.intrinsicHeight

        // 1. 智能判断：严格限定比例在 1.6f 到 1.8f 之间
        if (width > 0 && height > 0) {
            val ratio = width.toFloat() / height.toFloat()
            if (ratio in 1.6f..1.8f) {
                // 符合长方形比例，直接铺满
                holder.binding.appIcon.scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                holder.binding.appIcon.setImageDrawable(icon)
            } else {
                // 正方形或非标比例，走智能渐变背景+居中显示
                holder.binding.appIcon.scaleType = android.widget.ImageView.ScaleType.FIT_XY
                holder.binding.appIcon.setImageBitmap(getGradientStretchedBitmap(icon))
            }
        } else {
            holder.binding.appIcon.scaleType = android.widget.ImageView.ScaleType.FIT_XY
            holder.binding.appIcon.setImageBitmap(getGradientStretchedBitmap(icon))
        }

        holder.binding.appLabel.text = app.label
        holder.binding.root.setOnClickListener { onClick(app) }
        holder.binding.root.setOnLongClickListener {
            onLongClick?.invoke(app)
            onLongClick != null
        }
    }

    override fun getItemCount(): Int = apps.size

    /**
     * 智能渐变延伸算法：提取图标中心颜色向外晕染铺满。
     * 注意：这里不再做最后的 drawRoundRect，让外层 XML 的 clipToOutline 去切圆角！
     */
    private fun getGradientStretchedBitmap(drawable: Drawable): Bitmap {
        val targetWidth = 192
        val targetHeight = 110

        val srcBitmap = if (drawable is BitmapDrawable) {
            drawable.bitmap
        } else {
            val bmp = Bitmap.createBitmap(
                drawable.intrinsicWidth.coerceAtLeast(1),
                drawable.intrinsicHeight.coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }

        val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        var centerColor = srcBitmap.getPixel(srcBitmap.width / 2, srcBitmap.height / 2)
        if (centerColor == Color.TRANSPARENT) centerColor = Color.parseColor("#EEEEEE")

        var edgeColor = srcBitmap.getPixel(1, srcBitmap.height / 2)
        if (edgeColor == Color.TRANSPARENT) {
            edgeColor = Color.argb(150, Color.red(centerColor), Color.green(centerColor), Color.blue(centerColor))
        }

        val radius = Math.max(targetWidth, targetHeight).toFloat() / 1.5f
        val shader = RadialGradient(
            targetWidth / 2f, targetHeight / 2f, radius,
            centerColor, edgeColor,
            Shader.TileMode.CLAMP
        )
        paint.shader = shader
        canvas.drawRect(0f, 0f, targetWidth.toFloat(), targetHeight.toFloat(), paint)
        paint.shader = null

        val scale = Math.min(targetWidth.toFloat() / srcBitmap.width, targetHeight.toFloat() / srcBitmap.height)
        val scaledWidth = srcBitmap.width * scale
        val scaledHeight = srcBitmap.height * scale
        val left = (targetWidth - scaledWidth) / 2f
        val top = (targetHeight - scaledHeight) / 2f

        canvas.save()
        canvas.translate(left, top)
        canvas.scale(scale, scale)
        canvas.drawBitmap(srcBitmap, 0f, 0f, paint)
        canvas.restore()

        // 直接返回，绝不在这里做圆角（交给外层布局）
        return output
    }
}