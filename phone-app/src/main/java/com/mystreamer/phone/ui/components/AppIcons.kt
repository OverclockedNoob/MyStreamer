package com.mystreamer.phone.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Small built-in vector set avoids shipping the 35 MB Material extended icon library. */
object AppIcons {
    private fun icon(name: String, data: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        .addPath(pathData = PathParser().parsePathString(data).toNodes(), fill = SolidColor(Color.Black)).build()
    val tv = icon("tv", "M21,3H3C1.9,3 1,3.9 1,5V17C1,18.1 1.9,19 3,19H8L6,21V22H18V21L16,19H21C22.1,19 23,18.1 23,17V5C23,3.9 22.1,3 21,3ZM21,17H3V5H21Z")
    val movie = icon("movie", "M18,4L20,8H17L15,4H13L15,8H12L10,4H8L10,8H7L5,4H4C2.9,4 2,4.9 2,6V19C2,20.1 2.9,21 4,21H20C21.1,21 22,20.1 22,19V4Z")
    val audio = icon("audio", "M12,3V13.55C11.41,13.21 10.73,13 10,13C7.79,13 6,14.79 6,17C6,19.21 7.79,21 10,21C12.21,21 14,19.21 14,17V7H19V3Z")
    val queue = icon("queue", "M3,6H15V8H3ZM3,10H15V12H3ZM3,14H11V16H3ZM17,12V18.18C16.69,18.07 16.35,18 16,18C14.34,18 13,19.34 13,21C13,22.66 14.34,24 16,24C17.66,24 19,22.66 19,21V15H22V12Z")
    val pause = icon("pause", "M6,4H10V20H6ZM14,4H18V20H14Z")
    val stop = icon("stop", "M6,6H18V18H6Z")
    val previous = icon("previous", "M6,6H8V18H6ZM18,6V18L9,12Z")
    val next = icon("next", "M16,6H18V18H16ZM6,6V18L15,12Z")
    val rewind = icon("rewind", "M12,5V1L7,6L12,11V7C15.87,7 19,10.13 19,14C19,17.87 15.87,21 12,21C8.13,21 5,17.87 5,14H3C3,18.97 7.03,23 12,23C16.97,23 21,18.97 21,14C21,9.03 16.97,5 12,5ZM8,12H10V18H8ZM11,12H15V18H11ZM12,13V17H14V13Z")
    val forward = icon("forward", "M12,5V1L17,6L12,11V7C8.13,7 5,10.13 5,14C5,17.87 8.13,21 12,21C15.87,21 19,17.87 19,14H21C21,18.97 16.97,23 12,23C7.03,23 3,18.97 3,14C3,9.03 7.03,5 12,5ZM8,12H10V18H8ZM11,12H15V18H11ZM12,13V17H14V13Z")
    val volumeDown = icon("volumeDown", "M3,9V15H7L12,20V4L7,9ZM16,12C16,10.23 15,8.71 13.5,7.97V16.02C15,15.29 16,13.77 16,12Z")
    val volumeUp = icon("volumeUp", "M3,9V15H7L12,20V4L7,9ZM16.5,12C16.5,10.23 15.5,8.71 14,7.97V16.02C15.5,15.29 16.5,13.77 16.5,12ZM14,3.23V5.29C16.89,6.15 19,8.83 19,12C19,15.17 16.89,17.85 14,18.71V20.77C18.01,19.86 21,16.28 21,12C21,7.72 18.01,4.14 14,3.23Z")
    val subtitles = icon("subtitles", "M20,4H4C2.9,4 2,4.9 2,6V18C2,19.1 2.9,20 4,20H20C21.1,20 22,19.1 22,18V6C22,4.9 21.1,4 20,4ZM6,10H10V12H6ZM6,14H14V16H6ZM12,10H18V12H12ZM16,14H18V16H16Z")
    val up = icon("up", "M4,12L5.41,13.41L11,7.83V20H13V7.83L18.59,13.41L20,12L12,4Z")
    val down = icon("down", "M4,12L5.41,10.59L11,16.17V4H13V16.17L18.59,10.59L20,12L12,20Z")
    val delete = icon("delete", "M6,19C6,20.1 6.9,21 8,21H16C17.1,21 18,20.1 18,19V7H6ZM19,4H15.5L14.5,3H9.5L8.5,4H5V6H19Z")
}
