package com.example.zaliczenie

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import org.eclipse.paho.client.mqttv3.*
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence

@Serializable
object HomeRoute

class LedViewModel : ViewModel() {
    private var mqttClient: MqttClient? = null
    
    var temperature by mutableStateOf("--")
    var humidity by mutableStateOf("--")
    var ledStatus by mutableStateOf(false)
    var rValue by mutableStateOf("")
    var gValue by mutableStateOf("")
    var bValue by mutableStateOf("")

    init {
        connectToMqtt()
    }

    private fun connectToMqtt() {
        try {
            val serverUri = "tcp://broker.hivemq.com:1883"
            mqttClient = MqttClient(serverUri, MqttClient.generateClientId(), MemoryPersistence())
            val options = MqttConnectOptions().apply { isCleanSession = true }
            
            mqttClient?.setCallback(object : MqttCallback {
                override fun connectionLost(cause: Throwable?) {}
                override fun deliveryComplete(token: IMqttDeliveryToken?) {}
                override fun messageArrived(topic: String?, message: MqttMessage?) {
                    val payload = message?.toString() ?: ""
                    when (topic) {
                        "krosno/konrad/temp" -> temperature = payload
                        "krosno/konrad/humidity" -> humidity = payload
                    }
                }
            })
            
            mqttClient?.connect(options)
            mqttClient?.subscribe("krosno/konrad/temp")
            mqttClient?.subscribe("krosno/konrad/humidity")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun toggleLed() {
        val nextStatus = !ledStatus
        val msg = if (nextStatus) "ON" else "OFF"
        publish("krosno/konrad/led", msg)
        ledStatus = nextStatus
    }

    fun sendRgb() {
        val msg = "${rValue.ifEmpty { "0" }},${gValue.ifEmpty { "0" }},${bValue.ifEmpty { "0" }}"
        publish("krosno/konrad/rgb", msg)
    }

    private fun publish(topic: String, msg: String) {
        try {
            mqttClient?.publish(topic, MqttMessage(msg.toByteArray()))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation()
                }
            }
        }
    }
}

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = HomeRoute) {
        composable<HomeRoute> { HomeScreen() }
    }
}

@Composable
fun HomeScreen(vm: LedViewModel = viewModel()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(text = "Temperatura: ${vm.temperature} °C")
        Text(text = "Wilgotność: ${vm.humidity} %")
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = { vm.toggleLed() },
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = if (vm.ledStatus) "WYŁĄCZ DIODĘ" else "WŁĄCZ DIODĘ")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = vm.rValue,
                onValueChange = { vm.rValue = it },
                label = { Text("R") },
                modifier = Modifier.weight(1f).padding(4.dp)
            )
            OutlinedTextField(
                value = vm.gValue,
                onValueChange = { vm.gValue = it },
                label = { Text("G") },
                modifier = Modifier.weight(1f).padding(4.dp)
            )
            OutlinedTextField(
                value = vm.bValue,
                onValueChange = { vm.bValue = it },
                label = { Text("B") },
                modifier = Modifier.weight(1f).padding(4.dp)
            )
        }

        Button(
            onClick = { vm.sendRgb() },
            shape = RectangleShape,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) {
            Text("USTAW RGB")
        }
    }
}
