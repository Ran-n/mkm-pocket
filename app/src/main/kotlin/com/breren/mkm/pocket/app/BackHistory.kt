/*
+ Authors: 	Ran# <ran.hash@proton.me>
+ Created: 	2026/12/11 19:10:45.859690
+ Revised: 	2026/12/11 19:10:45.859690
*/

/*
 * Where Back goes in the web view's history while a card game is chosen:
 * Cardmarket's game chooser left in it is passed over, since going back
 * doesn't ask the web view client, which would send the chooser on.
 */
package com.breren.mkm.pocket.app

/**
 * The history index Back goes to from [current] among [urls] (the web view's back-forward list), passing over
 * every entry [passOver] says is the chooser; null when only such entries are before it (Back then asks to close).
 */
internal fun backTarget(
    urls: List<String>,
    current: Int,
    passOver: (String) -> Boolean,
): Int? = (current - 1 downTo 0).firstOrNull { !passOver(urls[it]) }
