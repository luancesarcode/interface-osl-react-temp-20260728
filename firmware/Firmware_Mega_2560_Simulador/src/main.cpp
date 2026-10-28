/*
 * Simulador de bancada para OSLMeter3001A - Arduino Mega 2560
 *
 * Este firmware simula a leitora que conversa com a aplicacao pela Serial
 * (USB, 115200 8N1). Ele nao aciona motores, PMT ou LEDs de leitura reais:
 * gera os mesmos frames do protocolo para validar a aplicacao Electron.
 *
 * Chave de recarga:
 *   D22 --- chave/botao --- GND
 *   INPUT_PULLUP: aberto = HIGH, fechado = LOW
 *   Cada transicao HIGH -> LOW adiciona 5 dosimetros virtuais.
 *
 * Indicadores opcionais:
 *   D23 -> LED TORRE (anodo por resistor de 220 ohms, catodo no GND)
 *   D24 -> LED CICLO (anodo por resistor de 220 ohms, catodo no GND)
 *   D13 -> LED integrado: pisca durante um ciclo
 *
 * Fluxo esperado:
 *   1. Grave este firmware no Mega pela porta COM5.
 *   2. Feche o monitor serial do PlatformIO para liberar a COM5.
 *   3. Feche/abra a chave de D22 para carregar 5 itens.
 *   4. Conecte a aplicacao em COM5 / 115200 e inicie o modo automatico.
 */

#include <Arduino.h>
#include <stdio.h>

namespace Pins {
constexpr uint8_t ReloadSwitch = 22;
constexpr uint8_t TowerLed = 23;
constexpr uint8_t CycleLed = 24;
constexpr uint8_t BuiltinLed = LED_BUILTIN;
}

namespace Protocol {
constexpr char Prefix[] = "#L1%";
constexpr char ReaderId[] = "3001A01";
}

// 0.20 deixa cada ciclo rapido para testes. Use 1.00 para aproximar o ritmo
// nominal (a leitura passa a durar os tempos enviados pela aplicacao).
constexpr float SimulationSpeed = 0.20f;
constexpr uint16_t DosimetersPerReload = 5;
constexpr uint16_t MaxTower = 500;

struct ReaderConfig {
  uint8_t mode = 1;
  uint8_t gain = 4;
  uint32_t readTimeMs = 3000;
  uint8_t readPower = 4;
  uint32_t eraseTimeMs = 5000;
  uint8_t erasePower = 4;
};

enum class CycleState : uint8_t {
  Idle,
  FeedingOrigin,
  FeedingDosimeter,
  FeedingBarcode,
  WaitingBarcodeConfirmation,
  ReadingHp10,
  ReadingHp007,
  WaitingDecision,
  Erasing,
  Rereading,
  WaitingRereadDecision,
  Ejecting,
  Autotest,
  TechnicalRead,
  TechnicalErase,
};

ReaderConfig config;
CycleState cycleState = CycleState::Idle;
String rxBuffer;
String currentBarcode;
uint16_t towerQuantity = 0;
uint32_t nextBarcodeNumber = 1;
uint32_t stateDeadline = 0;
uint8_t autotestStep = 0;
uint8_t technicalSample = 0;
bool reloadSwitchPrevious = HIGH;
bool releaseCurrentItem = false;
bool ejectSecondPhase = false;
unsigned long lastReloadEdge = 0;
unsigned long lastLedUpdate = 0;
bool builtinLedState = false;

uint32_t scaledDelay(uint32_t nominalMs) {
  const float scaled = nominalMs * SimulationSpeed;
  return static_cast<uint32_t>(scaled < 20.0f ? 20.0f : scaled);
}

bool deadlineReached(uint32_t now, uint32_t deadline) {
  return static_cast<int32_t>(now - deadline) >= 0;
}

void sendFrame(char kind, const String &value) {
  Serial.print(Protocol::Prefix);
  Serial.print(kind);
  Serial.print(value);
  Serial.print('&');
}

void sendState(const char *code) {
  sendFrame('I', code);
}

void sendCount(char channel, uint32_t value) {
  char formatted[12];
  snprintf(formatted, sizeof(formatted), "%09lu", static_cast<unsigned long>(value));
  sendFrame(channel, formatted);
}

void sendConfigTelemetry() {
  sendFrame('R', Protocol::ReaderId);
  char value[12];

  snprintf(value, sizeof(value), "%07lu", static_cast<unsigned long>(1240 + config.gain * 10));
  sendFrame('L', value);
  snprintf(value, sizeof(value), "%07lu", static_cast<unsigned long>(890 + config.readPower * 5));
  sendFrame('E', value);
  snprintf(value, sizeof(value), "%07lu", static_cast<unsigned long>(938 + config.erasePower * 5));
  sendFrame('F', value);
  sendFrame('V', "0001039");
  sendFrame('M', "0000000");
}

String makeBarcode() {
  char value[12];
  // IDs de 10 digitos no mesmo formato dos IDs gerados pelo simulador Python.
  snprintf(value, sizeof(value), "008%07lu", static_cast<unsigned long>(nextBarcodeNumber % 10000000UL));
  return String(value);
}

void updateIndicators() {
  digitalWrite(Pins::TowerLed, towerQuantity > 0 ? HIGH : LOW);
  digitalWrite(Pins::CycleLed, cycleState == CycleState::Idle ? LOW : HIGH);

  const unsigned long now = millis();
  if (now - lastLedUpdate >= 250) {
    lastLedUpdate = now;
    if (cycleState == CycleState::Idle) {
      builtinLedState = false;
    } else {
      builtinLedState = !builtinLedState;
    }
    digitalWrite(Pins::BuiltinLed, builtinLedState ? HIGH : LOW);
  }
}

void loadFiveDosimeters() {
  const uint16_t freeSlots = MaxTower - towerQuantity;
  const uint16_t amount = freeSlots < DosimetersPerReload ? freeSlots : DosimetersPerReload;
  towerQuantity += amount;
  // O usuario pediu uma recarga de 5; em uma torre cheia, nao ultrapassamos 500.
  sendFrame('T', String("000000") + String(towerQuantity));
}

void updateReloadSwitch() {
  const bool current = digitalRead(Pins::ReloadSwitch);
  const unsigned long now = millis();

  if (reloadSwitchPrevious == HIGH && current == LOW && now - lastReloadEdge >= 60) {
    lastReloadEdge = now;
    loadFiveDosimeters();
  }
  reloadSwitchPrevious = current;
}

void releaseDosimeter() {
  if (!releaseCurrentItem) {
    return;
  }
  if (towerQuantity > 0) {
    --towerQuantity;
  }
  ++nextBarcodeNumber;
  currentBarcode = "";
  releaseCurrentItem = false;
}

void finishEjection() {
  releaseDosimeter();
  cycleState = CycleState::Idle;
  sendState("0001011");
}

void startEjection(bool releaseItem) {
  if (cycleState == CycleState::Idle || cycleState == CycleState::Ejecting) {
    return;
  }
  releaseCurrentItem = releaseItem;
  ejectSecondPhase = false;
  cycleState = CycleState::Ejecting;
  sendState("0001001");
  stateDeadline = millis() + scaledDelay(900);
}

void startCycle() {
  if (cycleState != CycleState::Idle) {
    return;
  }

  if (towerQuantity == 0) {
    sendFrame('T', "000000000");
    sendState("0001011");
    return;
  }

  if (currentBarcode.length() == 0) {
    currentBarcode = makeBarcode();
  }
  cycleState = CycleState::FeedingOrigin;
  sendState("0000000");
  stateDeadline = millis() + scaledDelay(400);
}

void stopCycle() {
  const bool wasActive = cycleState != CycleState::Idle;
  cycleState = CycleState::Idle;
  releaseCurrentItem = false;
  if (wasActive) {
    sendState("0001101");
  }
}

void parseConfiguration(const String &body) {
  // M[1|2]G[0-9]L[5]P[0-9]Z[5]Q[0-9]
  if (body.length() < 20 || body.charAt(0) != 'M') {
    return;
  }
  config.mode = static_cast<uint8_t>(body.charAt(1) - '0');
  config.gain = static_cast<uint8_t>(body.charAt(3) - '0');
  config.readTimeMs = body.substring(5, 10).toInt();
  config.readPower = static_cast<uint8_t>(body.charAt(11) - '0');
  config.eraseTimeMs = body.substring(13, 18).toInt();
  config.erasePower = static_cast<uint8_t>(body.charAt(19) - '0');
  sendConfigTelemetry();
}

void startAutotest() {
  if (cycleState != CycleState::Idle) {
    return;
  }
  autotestStep = 0;
  cycleState = CycleState::Autotest;
  sendState("0001110");
  stateDeadline = millis() + scaledDelay(250);
}

void sendAutotestValue() {
  switch (autotestStep) {
    case 0:
      sendFrame('V', "0001032");
      break;
    case 1:
      sendFrame('E', "0000897");
      break;
    case 2:
      sendFrame('F', "0000905");
      break;
    case 3:
      sendFrame('L', "0012087");
      break;
    case 4:
      sendFrame('M', "0000000");
      break;
    default:
      break;
  }
}

void startTechnicalRead() {
  if (cycleState != CycleState::Idle) {
    return;
  }
  technicalSample = 0;
  cycleState = CycleState::TechnicalRead;
  stateDeadline = millis();
}

void sendTechnicalSample() {
  const uint32_t hp10 = 180 + technicalSample * 8UL;
  const uint32_t hp007 = hp10 / 2;
  const uint32_t led = 890 + technicalSample;
  const uint32_t light = 380 + technicalSample * 3UL;
  sendCount('A', hp10);
  sendCount('B', hp007);
  sendCount('E', led);
  char value[12];
  snprintf(value, sizeof(value), "%09u", technicalSample);
  sendFrame('T', value);
  sendCount('D', light);
}

void startTechnicalErase() {
  if (cycleState != CycleState::Idle) {
    return;
  }
  cycleState = CycleState::TechnicalErase;
  sendState("0000110");
  stateDeadline = millis() + scaledDelay(1500);
}

void handleCommand(const String &frame) {
  if (!frame.startsWith("#S1%") || !frame.endsWith("&")) {
    return;
  }

  const String body = frame.substring(4, frame.length() - 1);
  if (body.startsWith("M")) {
    parseConfiguration(body);
    return;
  }

  if (body == "C1001") {
    sendConfigTelemetry();
    sendState("0000000");
  } else if (body == "C0001") {
    startCycle();
  } else if (body == "C0010" || body == "C1010" || body == "SC1010") {
    stopCycle();
  } else if (body == "C0011") {
    startAutotest();
  } else if (body == "C0110") {
    if (cycleState == CycleState::WaitingBarcodeConfirmation) {
      cycleState = CycleState::ReadingHp10;
      stateDeadline = millis() + scaledDelay(350);
    }
  } else if (body == "C0101") {
    startEjection(true);
  } else if (body == "C1000") {
    if (cycleState == CycleState::WaitingDecision) {
      cycleState = CycleState::Erasing;
      sendState("0000110");
      stateDeadline = millis() + scaledDelay(config.eraseTimeMs * 70UL / 100UL);
    } else if (cycleState == CycleState::WaitingRereadDecision) {
      startEjection(true);
    }
  } else if (body == "C0100") {
    if (cycleState == CycleState::WaitingDecision || cycleState == CycleState::WaitingRereadDecision) {
      startEjection(true);
    }
  } else if (body == "SC1001") {
    startTechnicalRead();
  } else if (body == "SC1011") {
    startTechnicalErase();
  } else if (body == "SC1100") {
    sendFrame('D', "000001250");
  }
}

void readSupervisorySerial() {
  while (Serial.available() > 0) {
    const char incoming = static_cast<char>(Serial.read());

    if (incoming == '#') {
      rxBuffer = "#";
      continue;
    }
    if (rxBuffer.length() == 0) {
      continue;
    }

    rxBuffer += incoming;
    if (rxBuffer.length() > 128) {
      rxBuffer = "";
      continue;
    }
    if (incoming == '&') {
      handleCommand(rxBuffer);
      rxBuffer = "";
    }
  }
}

void updateCycle() {
  const unsigned long now = millis();
  if (!deadlineReached(now, stateDeadline)) {
    return;
  }

  switch (cycleState) {
    case CycleState::FeedingOrigin:
      sendState("0000001");
      cycleState = CycleState::FeedingDosimeter;
      stateDeadline = now + scaledDelay(400);
      break;

    case CycleState::FeedingDosimeter:
      sendState("0000010");
      cycleState = CycleState::FeedingBarcode;
      stateDeadline = now + scaledDelay(400);
      break;

    case CycleState::FeedingBarcode:
      sendState("0000011");
      cycleState = CycleState::WaitingBarcodeConfirmation;
      stateDeadline = now + scaledDelay(350);
      break;

    case CycleState::WaitingBarcodeConfirmation:
      sendFrame('C', String("S") + currentBarcode);
      sendState("0000100");
      // A aplicacao confirma o codigo; aguardamos C0110 sem bloquear a placa.
      stateDeadline = now + scaledDelay(3000);
      break;

    case CycleState::ReadingHp10: {
      const bool needsErase = (nextBarcodeNumber % 4UL) == 1UL;
      sendCount('A', needsErase ? 12845 : 2250);
      sendState("0010000");
      cycleState = CycleState::ReadingHp007;
      stateDeadline = now + scaledDelay(config.readTimeMs);
      break;
    }

    case CycleState::ReadingHp007: {
      const bool needsErase = (nextBarcodeNumber % 4UL) == 1UL;
      sendCount('B', needsErase ? 13910 : 2320);
      sendState("0010001");
      cycleState = CycleState::WaitingDecision;
      stateDeadline = now + scaledDelay(300);
      break;
    }

    case CycleState::WaitingDecision:
      sendState("0000101");
      // O proximo estado depende da aplicacao: C1000 ou C0100.
      stateDeadline = now + scaledDelay(3000);
      break;

    case CycleState::Erasing:
      sendState("0000111");
      cycleState = CycleState::Rereading;
      stateDeadline = now + scaledDelay(config.eraseTimeMs * 30UL / 100UL);
      break;

    case CycleState::Rereading:
      sendCount('A', 1950);
      sendCount('B', 1980);
      cycleState = CycleState::WaitingRereadDecision;
      stateDeadline = now + scaledDelay(300);
      break;

    case CycleState::WaitingRereadDecision:
      sendState("0001000");
      stateDeadline = now + scaledDelay(3000);
      break;

    case CycleState::Ejecting:
      if (!ejectSecondPhase) {
        sendState("0001010");
        ejectSecondPhase = true;
        stateDeadline = now + scaledDelay(600);
      } else {
        finishEjection();
      }
      break;

    case CycleState::Autotest:
      if (autotestStep < 5) {
        sendAutotestValue();
        ++autotestStep;
        if (autotestStep < 5) {
          stateDeadline = now + scaledDelay(300);
        } else {
          cycleState = CycleState::Idle;
        }
      } else {
        cycleState = CycleState::Idle;
      }
      break;

    case CycleState::TechnicalRead:
      if (technicalSample < 12) {
        sendTechnicalSample();
        ++technicalSample;
        stateDeadline = now + scaledDelay(100);
      } else {
        sendState("0000101");
        cycleState = CycleState::Idle;
      }
      break;

    case CycleState::TechnicalErase:
      sendState("0000101");
      cycleState = CycleState::Idle;
      break;

    case CycleState::Idle:
      break;
  }
}

void setup() {
  pinMode(Pins::ReloadSwitch, INPUT_PULLUP);
  pinMode(Pins::TowerLed, OUTPUT);
  pinMode(Pins::CycleLed, OUTPUT);
  pinMode(Pins::BuiltinLed, OUTPUT);

  Serial.begin(115200);
  rxBuffer.reserve(128);
  currentBarcode.reserve(12);

  reloadSwitchPrevious = HIGH;
  sendConfigTelemetry();
  sendState("0000000");
}

void loop() {
  readSupervisorySerial();
  updateReloadSwitch();
  updateCycle();
  updateIndicators();
}

