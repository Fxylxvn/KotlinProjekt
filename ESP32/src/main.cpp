#include <DHT.h>
#include <PubSubClient.h>
#include <WiFi.h>

const char *ssid = "Wokwi-GUEST";
const char *password = "";
const char *mqtt_server = "broker.hivemq.com";
const char *topic_led = "krosno/konrad/led";
const char *topic_temp = "krosno/konrad/temp";
const char *topic_hum = "krosno/konrad/humidity";
const char *topic_rgb = "krosno/konrad/rgb";

const int pinOut = 2;
const int pinR = 12, pinG = 13, pinB = 14;

DHT dht(4, DHT22);
WiFiClient espClient;
PubSubClient client(espClient);
unsigned long lastMsg = 0;

void setup_wifi() {
  WiFi.mode(WIFI_STA);
  WiFi.begin(ssid, password);
  while (WiFi.status() != WL_CONNECTED)
    delay(500);
}

void callback(char *topic, byte *payload, unsigned int length) {
  String msg((char *)payload, length);
  String t = String(topic);

  if (t == topic_rgb) {
    int r, g, b;
    if (sscanf(msg.c_str(), "%d,%d,%d", &r, &g, &b) == 3) {
      analogWrite(pinR, r);
      analogWrite(pinG, g);
      analogWrite(pinB, b);
    }
  } else if (t == topic_led) {
    digitalWrite(pinOut, (msg.equalsIgnoreCase("ON")) ? HIGH : LOW);
  }
}

void reconnect() {
  while (!client.connected()) {
    String clientId = "ESP32Client-" + String(random(0, 1000));
    if (client.connect(clientId.c_str())) {
      client.subscribe(topic_led);
      client.subscribe(topic_rgb);
    } else {
      delay(5000);
    }
  }
}

void setup() {
  Serial.begin(115200);
  pinMode(pinOut, OUTPUT);
  pinMode(pinR, OUTPUT);
  pinMode(pinG, OUTPUT);
  pinMode(pinB, OUTPUT);

  dht.begin();
  setup_wifi();

  client.setServer(mqtt_server, 1883);
  client.setCallback(callback);
}

void loop() {
  if (!client.connected())
    reconnect();
  client.loop();

  unsigned long now = millis();
  if (now - lastMsg > 5000) {
    lastMsg = now;
    float t = dht.readTemperature();
    float h = dht.readHumidity();

    if (!isnan(t)) {
      String tStr = String(t, 2);
      client.publish(topic_temp, tStr.c_str());
      Serial.printf("Temp: %s *C\n", tStr.c_str());
    }
    if (!isnan(h)) {
      String hStr = String(h, 2);
      client.publish(topic_hum, hStr.c_str());
      Serial.printf("Hum: %s %%\n", hStr.c_str());
    }
  }
}