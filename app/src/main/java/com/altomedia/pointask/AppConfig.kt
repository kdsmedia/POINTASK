package com.altomedia.pointask

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

object AppConfig {
    private var state by mutableStateOf(AdminConfig())
    private var started = false

    val current: AdminConfig get() = state

    fun start() {
        if (started) return
        started = true
        val registered = runCatching {
            FirebaseDatabase.getInstance().getReference("config/admin")
                .addValueEventListener(object : ValueEventListener {
                    override fun onDataChange(snapshot: DataSnapshot) {
                        state = snapshot.toAdminConfig()
                    }

                    override fun onCancelled(error: DatabaseError) { started = false }
                })
        }.isSuccess
        if (!registered) started = false
    }
}
