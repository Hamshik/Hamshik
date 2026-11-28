#include "CloudVar.hpp"
#include "DHT.h"

#define LDR_PIN 33
#define DHT_PIN 18
#define DHT_TYPE DHT11

class Sensor {
public:

  DHT& dht = *new DHT(DHT_PIN, DHT_TYPE);
  CloudVar<bool>& lightSen = *new CloudVar<bool>("light intensity", false, RO);
  CloudVar<int>& temp = *new CloudVar<int>("temperature", 0, RO, 0, 125);

  void readSensors();
  void begin() const {
    pinMode(LDR_PIN, INPUT);
    dht.begin();
  }
};