package com.example.grass

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.grass.ui.theme.GrassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val vm = androidx.lifecycle.ViewModelProvider(this)[com.example.grass.todo.TodoViewModel::class.java]
        
        // Handle intent from notification
        intent?.let {
            val id = it.getLongExtra("item_id", -1L)
            val type = it.getStringExtra("item_type")
            if (id != -1L && type != null) {
                vm.onNotificationClicked(type, id)
            }
        }

        val requestPermissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted: Boolean ->
            // no-op: if granted, notifications can be shown by alarms
        }

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            GrassTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    com.example.grass.todo.TodoScreen(vm)
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val vm = androidx.lifecycle.ViewModelProvider(this)[com.example.grass.todo.TodoViewModel::class.java]
        intent?.let {
            val id = it.getLongExtra("item_id", -1L)
            val type = it.getStringExtra("item_type")
            if (id != -1L && type != null) {
                vm.onNotificationClicked(type, id)
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    GrassTheme {
        Greeting("Android")
    }
}