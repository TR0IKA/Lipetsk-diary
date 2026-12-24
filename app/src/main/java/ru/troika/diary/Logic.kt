package ru.troika.diary

/** Сколько пятёрок подряд нужно, чтобы средний балл дошёл до [target]. */
fun fivesNeeded(marks: List<Int>, target: Double): Int {
    require(target < 5.0)
    var sum = marks.sum()
    var count = marks.size
    var needed = 0
    while (count == 0 || sum.toDouble() / count < target) {
        sum += 5
        count++
        needed++
    }
    return needed
}

/** true, если версия [remote] (x.y.z, можно с «v») новее [current]. */
fun isNewer(remote: String, current: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
    val a = parts(remote)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val diff = a.getOrElse(i) { 0 } - b.getOrElse(i) { 0 }
        if (diff != 0) return diff > 0
    }
    return false
}
