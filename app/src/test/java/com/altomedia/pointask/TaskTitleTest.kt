package com.altomedia.pointask

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskTitleTest {
    private fun task(id: String = "task-1", title: String, category: String = "video") = Task(
        id = id,
        title = title,
        desc = "Tonton video sampai selesai.",
        category = category,
        points = 100,
        url = "",
    )

    @Test fun judulVideoTidakMemakaiDurasi() =
        assertEquals("TONTON VIDEO", task(title = "TONTON VIDEO 60 MENIT").displayTitle())

    @Test fun judulVideoTidakMemakaiKeterangan() =
        assertEquals("TONTON VIDEO", task(title = "Tonton video sampai selesai.").displayTitle())

    @Test fun judulNonVideoTetap() =
        assertEquals("Isi Survey", task(title = "Isi Survey", category = "survey").displayTitle())
}
