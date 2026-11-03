package com.sighmon.spacextv.ui

/** BitmapFactory treats zero as one, but our dimension arithmetic must start at one. */
internal fun imageSampleSize(width: Int, height: Int): Int {
    var sampleSize = 1
    while (maxOf(width, height) / sampleSize > 3840) sampleSize *= 2
    return sampleSize
}
