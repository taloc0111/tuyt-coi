package com.tuytcoi.tv

import kotlin.random.Random

object Reminders {
    val coachNotes get() = if (Lang.english) coachEnglish else coachVietnamese
    private val coachEnglish = listOf(
        "You have watched enough for today.\nLook far away and find three green things to rest your eyes!",
        "Time to put the remote away!\nStand up, stretch your arms high, then bend down and touch your knees!",
        "Watch time is over for today.\nWhat made you laugh the most? Tell everyone so they can laugh too!",
        "Let's say goodbye to the screen!\nGrab some paper and crayons and draw your favorite character from today!",
        "That is all for today, my friend!\nPick a book and ask Mom or Dad to read a page with you!",
        "It is time to rest your eyes!\nTake a sip of water, close your eyes and listen for three sounds around you!",
        "Time is up, let's play guess the animal!\nWaddle like a duck and see if your family can guess it!"
    )
    private val coachVietnamese = listOf(
        "Hôm nay con đã xem đủ giờ rồi.\nCon thử nhìn ra xa và tìm ba thứ màu xanh để đôi mắt được nghỉ nhé!",
        "Đến giờ cất điều khiển rồi con ơi!\nCon đứng dậy, vươn hai tay thật cao rồi cúi xuống chạm đầu gối cùng gà nhé!",
        "Giờ xem hôm nay đã hết rồi.\nĐiều gì làm con cười nhất lúc xem? Con kể cho cả nhà cùng cười nhé!",
        "Mình tạm biệt màn hình thôi nào!\nCon lấy giấy và bút màu, vẽ lại nhân vật mà con thích nhất hôm nay nhé!",
        "Hôm nay mình xem đến đây thôi, con nhé!\nCon chọn một cuốn truyện, rồi rủ bố mẹ cùng đọc một trang nào!",
        "Đã đến lúc cho mắt nghỉ rồi con ơi!\nCon uống một ngụm nước rồi thử nhắm mắt, lắng nghe ba âm thanh quanh mình nhé!",
        "Hết giờ xem rồi, mình chơi trò đoán con vật nào!\nCon thử đi lạch bạch như chú vịt xem cả nhà có đoán ra không nhé!"
    )

    // Keep the remaining choices across launches and avoid a repeat between rounds.
    data class CoachDraw(val note: String, val remaining: Set<String>)

    fun drawCoachNote(remaining: Set<String>, previous: String?, random: Random = Random.Default): CoachDraw {
        val pool = coachNotes.filter { it in remaining }.ifEmpty { coachNotes }
        val note = pool.filterNot { it == previous }.ifEmpty { pool }.random(random)
        return CoachDraw(note, pool.toSet() - note)
    }

    const val RANDOM = -1
    // Both lists keep the same order because the chosen position is stored.
    val messages get() = if (Lang.english) messagesEnglish else messagesVietnamese
    private val messagesEnglish = listOf(
        "Let's rest our eyes for a bit!",
        "Let's stand up and stretch!",
        "Let's get some water!",
        "Let's play with the family!",
        "Let's take a break for healthy eyes!",
        "Try looking far away for a moment!",
        "Tell your parents what you just learned!",
        "Let's go find a good book!",
        "Try drawing your favorite thing!",
        "Blink a few times to relax your eyes!"
    )
    // The first five positions are stored by older app versions.
    private val messagesVietnamese = listOf(
        "Mình nghỉ mắt một chút nhé!",
        "Cùng đứng dậy vươn vai nào!",
        "Mình đi uống nước nhé!",
        "Cùng chơi với cả nhà nào!",
        "Mình nghỉ ngơi cho mắt khỏe nhé!",
        "Con thử nhìn ra xa một chút nhé!",
        "Con kể bố mẹ nghe điều vừa học nhé!",
        "Cùng đi tìm một cuốn sách hay nào!",
        "Con thử vẽ điều con thích nhất nhé!",
        "Mình chớp mắt vài lần cho đỡ mỏi nhé!"
    )
    val choices = messagesVietnamese.indices.toList() + RANDOM

    fun pick(selected: Int, previous: Int, random: Random = Random.Default): Int {
        if (selected != RANDOM) return selected.takeIf { it in messages.indices } ?: 0
        if (previous !in messages.indices) return random.nextInt(messages.size)
        val index = random.nextInt(messages.size - 1)
        return if (index >= previous) index + 1 else index
    }
}

enum class ReminderPlace { DASHBOARD, POPUP }
