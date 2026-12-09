package com.studyroom.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.studyroom.app.data.FirebaseAuthRepository
import com.studyroom.app.data.FirestoreBookingRepository
import com.studyroom.app.data.FirestoreRoomRepository
import com.studyroom.app.navigation.AppNavGraph
import com.studyroom.app.ui.theme.StudyRoomTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val authRepository = FirebaseAuthRepository()
        val roomRepository = FirestoreRoomRepository()
        val bookingRepository = FirestoreBookingRepository()
        setContent {
            StudyRoomTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AppNavGraph(
                        authRepository = authRepository,
                        roomRepository = roomRepository,
                        bookingRepository = bookingRepository,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }
    }
}
