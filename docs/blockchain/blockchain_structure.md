# 🏥 Sağlık Kayıt Sistemi — Blockchain Mimarisi

**Yazar:** Member 2 — Blockchain Developer  
**Stack:** Solidity ^0.8.19 | Hardhat | Ethers.js | OpenZeppelin  
**Ağ:** Localhost (Hardhat Node) → Sepolia Testnet  
**Revizyon:** v3.0 — Proje kapsamına göre sadeleştirildi

---

## İçindekiler

1. [Neden Blockchain?](#1-neden-blockchain)
2. [Temel Prensip — Zincirde Ne Saklanır?](#2-temel-prensip--zincirde-ne-saklanır)
3. [Kritik Mimari Karar: Backend Relayer Pattern](#3-kritik-mimari-karar-backend-relayer-pattern)
4. [Sistem Akışı](#4-sistem-akışı)
5. [Dizin Yapısı](#5-dizin-yapısı)
6. [Smart Contract Mimarisi](#6-smart-contract-mimarisi)
7. [RBAC — Rol Tabanlı Erişim Kontrolü](#7-rbac--rol-tabanlı-erişim-kontrolü)
8. [Veri Yapıları](#8-veri-yapıları)
9. [Fonksiyon Kataloğu](#9-fonksiyon-kataloğu)
10. [Event Sistemi](#10-event-sistemi)
11. [Güvenlik Analizi](#11-güvenlik-analizi)
12. [Hardhat Kurulumu](#12-hardhat-kurulumu)
13. [Deployment & ABI Export](#13-deployment--abi-export)
14. [Test Stratejisi](#14-test-stratejisi)
15. [Backend Entegrasyon Özeti](#15-backend-entegrasyon-özeti)
16. [Geliştirme Roadmap](#16-geliştirme-roadmap)

---

## 1. Neden Blockchain?

| Sorun | Geleneksel Sistem | Blockchain ile Çözüm |
|---|---|---|
| **Veri Bütünlüğü** | DB kaydı sessizce değiştirilebilir | Zincire yazılan hash değiştirilemez |
| **Audit Trail** | Log dosyaları silinebilir | Event'ler zincirde kalıcıdır |
| **Sahiplik Kanıtı** | "Kim yükledi?" tartışmalıdır | `uploadedBy` + `block.timestamp` sabitlenir |
| **Manipülasyon Tespiti** | Zordur | SHA-256 mismatch anında tespit edilir |
| **Kayıt Geçmişi** | Güncelleme üzerine yazar | `previousHash` ile versiyon zinciri |

**Bu sistem bir "hash anchor" sistemidir.** Gerçek tıbbi dosyalar zincire girmez; PostgreSQL'de durur. Blockchain yalnızca "bu dosya, bu doktor tarafından, bu tarihte yüklendi ve değiştirilmedi" güvencesini verir.

---

## 2. Temel Prensip — Zincirde Ne Saklanır?

```
╔══════════════════════════════════════════════════════════════════╗
║  ZINCIRE ASLA YAZILMAZ:                                         ║
║  ✗ Hasta adı, TC, doğum tarihi                                  ║
║  ✗ Tıbbi bulgular, teşhis metinleri                             ║
║  ✗ Dosya içerikleri (PDF, görüntü vb.)                          ║
║                                                                  ║
║  ZINCIRE YAZILIR:                                               ║
║  ✓ bytes32 recordHash   → SHA-256(dosya_byte_içeriği)           ║
║  ✓ bytes32 patientId    → keccak256(hasta_uuid + SECRET_SALT)   ║
║  ✓ address uploadedBy   → doktorun Ethereum cüzdan adresi       ║
║  ✓ uint256 timestamp    → block.timestamp                       ║
║  ✓ bytes32 recordType   → keccak256("LAB") vb.                  ║
║  ✓ bool isValid         → soft-delete flag                      ║
║  ✓ bytes32 previousHash → önceki versiyon hash'i (0x00 = yeni)  ║
╚══════════════════════════════════════════════════════════════════╝
```

### PatientId Neden Salt ile Üretilir?

```java
// YAPILMAZ — salt yok
byte[] patientId = Hash.sha3(uuid.getBytes());

// YAPILIR — salt ile
String salted    = uuid + System.getenv("PATIENT_ID_SALT");
byte[] patientId = Hash.sha3(salted.getBytes(StandardCharsets.UTF_8));
```

UUID v4 zaten yüksek entropilidir fakat salt eklemek:
- Gelecekte ID formatı değişirse (sequential integer gibi) koruma sağlar
- DB sızması + zincir verisi kombinasyonundan hasta tespitini engeller
- Sıfır maliyetli ekstra bariyer

Salt değeri ortam değişkeninde tutulur; kaynak koda girmez ve değiştirilmez (değişirse tüm mevcut `patientId`'ler geçersiz olur).

---

## 3. Kritik Mimari Karar: Backend Relayer Pattern

> Bu bölümü atlamayın. Yanlış kurgu, tüm `addRecord` çağrılarının revert yemesine neden olur.

### Sorun: `msg.sender` Çatışması

Spring Boot, Web3j ile blockchain'e TX gönderir. Bu durumda:

```
Kontrata giden TX'in msg.sender'ı  = Spring Boot sistem cüzdanı (SYSTEM_ADMIN_ROLE)
Kontratın beklediği                = msg.sender'ın DOCTOR_ROLE'a sahip olması
Sonuç                              = ❌ REVERT
```

Doktor React'ta butona basar, istek Spring Boot'a gelir, Spring Boot TX'i kendi cüzdanıyla gönderir. Doktorun adresi TX'te yoktur.

### Çözüm: `actualDoctorAddress` Parametresi

```solidity
// ❌ YANLIŞ — msg.sender doktor değil
function addRecord(bytes32 patientId, bytes32 recordHash, bytes32 recordType)
    public onlyRole(DOCTOR_ROLE) { ... }

// ✅ DOĞRU — Backend sistem cüzdanıyla çağırır, doktor adresini parametre olarak geçer
function addRecord(
    bytes32 patientId,
    bytes32 recordHash,
    bytes32 recordType,
    address actualDoctorAddress     // Spring Boot bu alanı JWT'den doldurur
)
    external
    onlyRole(SYSTEM_ADMIN_ROLE)     // Sadece backend çağırabilir
    whenNotPaused
    nonReentrant
{
    // Kontrat backend'e kör güven vermez; kendi kurallarını uygular
    require(hasRole(DOCTOR_ROLE, actualDoctorAddress), "Not a registered doctor");
    require(accessPermissions[patientId][actualDoctorAddress], "Doctor has no access");
    require(!recordHashExists[recordHash], "Duplicate record hash");
    require(patientAddresses[patientId] != address(0), "Patient not registered");

    patientRecords[patientId].push(MedicalRecord({
        recordHash:   recordHash,
        uploadedBy:   actualDoctorAddress,  // Backend adresi değil, gerçek doktor
        timestamp:    block.timestamp,
        isValid:      true,
        recordType:   recordType,
        previousHash: bytes32(0)
    }));

    recordHashExists[recordHash] = true;
    recordCount[patientId]++;
    emit RecordAdded(patientId, recordHash, actualDoctorAddress, block.timestamp, recordType);
}
```

Aynı pattern erişim fonksiyonları için de geçerlidir. Hastalar cüzdan kullanmadığından backend, hasta adına `grantAccess` / `revokeAccess` çağırır.

### Kabul Edilen Trade-off

Bu mimaride "bu kaydı X doktoru yükledi" bilgisi zincire yazılır ama imzalayan aslında backend cüzdanıdır. Backend ele geçirilirse sahte doktor adresi gönderilebilir. Kontrat içi çift kontrol (`hasRole` + `accessPermissions`) bunu zorlaştırır ama tamamen önleyemez. Bu, proje kapsamı için kabul edilmiş bir trade-off'tur.

---

## 4. Sistem Akışı

### Kayıt Ekleme

```
Doktor → React UI
  [1] Dosyayı seçer, "Yükle" butonuna basar
  [2] POST /api/records → Spring Boot
  [3] Backend: JWT'den doktorun kimliğini ve wallet adresini alır
  [4] Backend: Dosyayı PostgreSQL'e kaydeder
  [5] Backend: SHA-256(dosya_bytes) = recordHash
  [6] Backend: keccak256(patientUUID + SALT) = patientId
  [7] Backend: addRecord(patientId, recordHash, recordType, doctorWallet) TX gönderir
       └── msg.sender = SİSTEM CÜZDANI
       └── actualDoctorAddress = doktorun wallet adresi
  [8] Kontrat: SYSTEM_ADMIN ✓ | DOCTOR_ROLE ✓ | erişim ✓ | duplicate yok ✓
  [9] Kontrat: recordHash zincire yazılır, uploadedBy = doktor adresi
 [10] Kontrat: RecordAdded event emit edilir
 [11] Backend: TX hash'i PostgreSQL'e kaydeder
 [12] React: "Başarıyla yüklendi" bildirimi
```

### Erişim Verme (Hasta → Doktor)

```
Hasta → React UI
  [1] Doktoru seçer, "Erişim Ver" butonuna basar
  [2] POST /api/access/grant → Spring Boot
  [3] Backend: JWT'den hasta kimliğini doğrular
  [4] Backend: grantAccess(patientId, doctorWallet) TX gönderir
  [5] Kontrat: accessPermissions[patientId][doctor] = true
  [6] Kontrat: AccessGranted event emit edilir
```

### Kayıt Doğrulama

```
Herhangi bir taraf → "Bu dosya orijinal mi?"
  [1] Spring Boot: SHA-256(dosya_bytes) = hash
  [2] verifyRecord(patientId, hash) çağrısı (view — gas yok)
  [3] Kontrat: (exists, isValid, timestamp, uploadedBy) döner
      exists=true + isValid=true  → ✅ DOĞRULANMIŞ
      exists=true + isValid=false → ⚠️ GEÇERSİZ KILINMIŞ
      exists=false                → ❌ ZİNCİRDE YOK / TAHRİF
```

---

## 5. Dizin Yapısı

```
/blockchain/
├── contracts/
│   └── MedicalRecordRegistry.sol
├── scripts/
│   └── deploy.js                 ← Deploy + ABI'yi backend/frontend'e kopyalar
├── test/
│   └── MedicalRecordRegistry.test.js
├── hardhat.config.js
├── package.json
└── .env

/backend/src/main/resources/
└── contracts/
    └── MedicalRecordRegistry.json    ← deploy.js otomatik kopyalar

/frontend/src/contracts/
└── MedicalRecordRegistry.json        ← deploy.js otomatik kopyalar
```

---

## 6. Smart Contract Mimarisi

### Neden Tek Kontrat?

Cross-contract call, reentrancy surface alanını artırır ve gas maliyetini yükseltir. OpenZeppelin `AccessControl` zaten tüm RBAC ihtiyacını karşılıyor; ayrı bir kontrata gerek yok.

### Kontrat İmzası

```solidity
// SPDX-License-Identifier: MIT
pragma solidity ^0.8.19;

import "@openzeppelin/contracts/access/AccessControl.sol";
import "@openzeppelin/contracts/security/Pausable.sol";
import "@openzeppelin/contracts/security/ReentrancyGuard.sol";

contract MedicalRecordRegistry is AccessControl, Pausable, ReentrancyGuard {
    // ...
}
```

| Base Contract | Neden? |
|---|---|
| `AccessControl` | Çok rollü RBAC. `Ownable`'dan çok daha esnek. |
| `Pausable` | Kritik bir hata bulunursa `pause()` ile sistemi durdur. |
| `ReentrancyGuard` | ETH transferi yok ama defense-in-depth prensibi. |

---

## 7. RBAC — Rol Tabanlı Erişim Kontrolü

### Hiyerarşi

```
DEFAULT_ADMIN_ROLE
       │
       └── SYSTEM_ADMIN_ROLE  ←  Spring Boot backend cüzdanı
               │
               ├── registerDoctor() / removeDoctor()
               ├── registerPatient()
               ├── addRecord(..., actualDoctorAddress)
               ├── grantAccess() / revokeAccess()
               └── pause() / unpause()

DOCTOR_ROLE    → verifyRecord() gibi view fonksiyonlar için rezerve
PATIENT_ROLE   → Gelecekte direct TX için rezerve; şimdilik backend aracılık eder
```

### Rol Sabitleri

```solidity
bytes32 public constant SYSTEM_ADMIN_ROLE = keccak256("SYSTEM_ADMIN_ROLE");
bytes32 public constant DOCTOR_ROLE       = keccak256("DOCTOR_ROLE");
bytes32 public constant PATIENT_ROLE      = keccak256("PATIENT_ROLE");
```

Neden `keccak256("STRING")`? `AccessControl` rolleri `bytes32` olarak saklar. String kullanmak hem pahalıdır hem de tip güvensizdir. Keccak hash deterministik ve sabit maliyetlidir.

### Constructor

```solidity
constructor(address systemAdmin) {
    _grantRole(DEFAULT_ADMIN_ROLE, systemAdmin);
    _grantRole(SYSTEM_ADMIN_ROLE,  systemAdmin);

    _setRoleAdmin(DOCTOR_ROLE,  SYSTEM_ADMIN_ROLE);
    _setRoleAdmin(PATIENT_ROLE, SYSTEM_ADMIN_ROLE);
}
```

`systemAdmin` = deploy scriptinde geçilen Spring Boot backend cüzdan adresi.

---

## 8. Veri Yapıları

### MedicalRecord Struct

```solidity
struct MedicalRecord {
    bytes32 recordHash;    // SHA-256(dosya_içeriği)
    address uploadedBy;    // Gerçek doktorun adresi (actualDoctorAddress)
    uint256 timestamp;     // block.timestamp
    bool    isValid;       // false = soft-delete; audit trail korunur
    bytes32 recordType;    // keccak256("LAB") | keccak256("PRESCRIPTION") | vb.
    bytes32 previousHash;  // bytes32(0) = yeni kayıt | eski hash = güncelleme
}
```

### `previousHash` — Record Versioning

Tıbbi raporlar silinmez, evrilir. Radyolog ilk MRI raporuna ek bulgu ekler:

```
Hash_A  (İlk rapor     — previousHash = 0x00...00)
  ↑ bağlı
Hash_B  (Ek bulgu      — previousHash = Hash_A)
  ↑ bağlı
Hash_C  (Nihai rapor   — previousHash = Hash_B)
```

Bu zinciri traverse ederek bir kaydın tüm versiyonlarına ulaşılabilir.

### Storage Mapping'leri

```solidity
// patientId → kayıt listesi
mapping(bytes32 => MedicalRecord[]) private patientRecords;

// patientId → doctorAddress → erişim var mı?
mapping(bytes32 => mapping(address => bool)) private accessPermissions;

// Duplicate koruması: hash zincirde var mı?
mapping(bytes32 => bool) private recordHashExists;

// Toplam kayıt sayısı (pagination için)
mapping(bytes32 => uint256) public recordCount;

// Hasta adres eşleşmesi
mapping(bytes32 => address) private patientAddresses;
```

**Neden `MedicalRecord[]` array?** `getRecord(patientId, index)` ile `O(1)` erişim sağlar. Array'in tamamı hiçbir zaman tek seferde döndürülmez; backend `recordCount` ile toplam sayıyı öğrenip sayfalı sorgular yapar.

---

## 9. Fonksiyon Kataloğu

### Admin Fonksiyonları `onlyRole(SYSTEM_ADMIN_ROLE)`

```solidity
function registerDoctor(address doctorAddress) external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// → DoctorRegistered event

function removeDoctor(address doctorAddress) external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// → DoctorRemoved event

function registerPatient(bytes32 patientId, address patientAddress)
    external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// → PatientRegistered event

function pause()   external onlyRole(SYSTEM_ADMIN_ROLE)
function unpause() external onlyRole(SYSTEM_ADMIN_ROLE)
```

### Kayıt Fonksiyonları `onlyRole(SYSTEM_ADMIN_ROLE)`

```solidity
// Yeni kayıt
function addRecord(
    bytes32 patientId,
    bytes32 recordHash,
    bytes32 recordType,
    address actualDoctorAddress
) external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused nonReentrant
// Kontrol: DOCTOR_ROLE ✓ | erişim ✓ | duplicate yok ✓ | hasta kayıtlı ✓
// uploadedBy = actualDoctorAddress, previousHash = bytes32(0)
// → RecordAdded event

// Güncellenmiş versiyon
function addRecordVersion(
    bytes32 patientId,
    bytes32 newRecordHash,
    bytes32 recordType,
    bytes32 previousRecordHash,   // Bağlanacak eski kayıt hash'i
    address actualDoctorAddress
) external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused nonReentrant
// Kontrol: previousRecordHash zincirde var mı ✓
// → RecordVersionAdded event

// Geçersiz kılma (soft-delete)
function invalidateRecord(
    bytes32 patientId,
    uint256 recordIndex,
    address actualDoctorAddress
) external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// Sadece kaydı yükleyen doktor invalidate edebilir
// → RecordInvalidated event
```

### Erişim Fonksiyonları `onlyRole(SYSTEM_ADMIN_ROLE)`

```solidity
function grantAccess(bytes32 patientId, address doctorAddress)
    external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// Kontrol: hasta kayıtlı ✓ | doktor DOCTOR_ROLE sahibi ✓ | zaten verilmemiş ✓
// → AccessGranted event

function revokeAccess(bytes32 patientId, address doctorAddress)
    external onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused
// → AccessRevoked event
```

### View Fonksiyonları (Gas yok — sadece okuma)

```solidity
function getRecord(bytes32 patientId, uint256 index)
    external view returns (MedicalRecord memory)

function getRecordCount(bytes32 patientId)
    external view returns (uint256)

function verifyRecord(bytes32 patientId, bytes32 recordHash)
    external view returns (bool exists, bool isValid, uint256 timestamp, address uploadedBy)

function hasAccess(bytes32 patientId, address doctor)
    external view returns (bool)

function isDoctor(address account)  external view returns (bool)
function isPatient(address account) external view returns (bool)
```

---

## 10. Event Sistemi

Event'ler transaction log'larına kalıcı olarak yazılır, değiştirilemez ve okumak ücretsizdir.

```solidity
event RecordAdded(
    bytes32 indexed patientId,
    bytes32 indexed recordHash,
    address indexed uploadedBy,
    uint256 timestamp,
    bytes32 recordType
);

event RecordVersionAdded(
    bytes32 indexed patientId,
    bytes32 indexed newRecordHash,
    bytes32         previousRecordHash,
    address         uploadedBy,
    uint256         timestamp
);

event RecordInvalidated(
    bytes32 indexed patientId,
    uint256 indexed recordIndex,
    address         invalidatedBy
);

event AccessGranted(
    bytes32 indexed patientId,
    address indexed doctor,
    uint256         timestamp
);

event AccessRevoked(
    bytes32 indexed patientId,
    address indexed doctor,
    uint256         timestamp
);

event DoctorRegistered(address indexed doctorAddress, uint256 timestamp);
event PatientRegistered(bytes32 indexed patientId, address indexed patientAddress);
```

### `indexed` Neden Önemli?

`indexed` parametreler Bloom filter'a girer; Ethers.js veya Web3j ile etkin filtreleme yapılabilir. Maksimum 3 parametre `indexed` olabilir.

---

## 11. Güvenlik Analizi

### msg.sender / actualDoctorAddress Riski
Backend ele geçirilirse sahte `actualDoctorAddress` gönderilebilir. Kontrat içi `hasRole` + `accessPermissions` çift kontrolü bunu zorlaştırır. Kabul edilmiş bir proje kapsamı trade-off'udur.

### Reentrancy
`ReentrancyGuard` + CEI (Checks-Effects-Interactions) pattern. ETH transferi yok; risk teorik ama alışkanlık olarak korundu.

### Duplicate Hash Attack
`mapping(bytes32 => bool) recordHashExists` ile önlenir. Aynı hash iki kez yazılamaz.

### DOS — Unbounded Array
`getRecord(patientId, index)` ile pagination. Array hiçbir zaman tamamıyla döndürülmez.

### Timestamp Manipulation
Miner ~15 saniye sapma yapabilir. Saniye hassasiyeti bu proje için yeterli.

### patientId Rainbow Table
`keccak256(UUID + SECRET_SALT)` ile azaltılmış. Detay: Bölüm 2.

---

## 12. Hardhat Kurulumu

```bash
cd blockchain

npm init -y
npm install --save-dev hardhat @nomicfoundation/hardhat-toolbox
npm install @openzeppelin/contracts
npm install dotenv
```

### `hardhat.config.js`

```javascript
require("@nomicfoundation/hardhat-toolbox");
require("dotenv").config();

module.exports = {
  solidity: {
    version: "0.8.19",
    settings: { optimizer: { enabled: true, runs: 200 } },
  },
  networks: {
    hardhat:   { chainId: 31337 },
    localhost: { url: "http://127.0.0.1:8545", chainId: 31337 },
    sepolia: {
      url:      process.env.SEPOLIA_RPC_URL,
      accounts: [process.env.DEPLOYER_PRIVATE_KEY],
      chainId:  11155111,
    },
  },
  gasReporter: {
    enabled: process.env.REPORT_GAS !== undefined,
  },
};
```

### `.env`

```env
# ASLA git'e commit etme!
DEPLOYER_PRIVATE_KEY=0x...
SEPOLIA_RPC_URL=https://eth-sepolia.g.alchemy.com/v2/YOUR_KEY
REPORT_GAS=true
```

`.gitignore`'a ekle: `.env`, `node_modules/`, `artifacts/`, `cache/`, `deployments/`

---

## 13. Deployment & ABI Export

Deploy scripti hem ağa deploy eder hem ABI + adresi backend ve frontend'e kopyalar.

```javascript
// scripts/deploy.js
const { ethers, network } = require("hardhat");
const fs   = require("fs");
const path = require("path");

async function main() {
  const [deployer] = await ethers.getSigners();
  console.log("Deploying with:", deployer.address);

  const Registry = await ethers.getContractFactory("MedicalRecordRegistry");
  const registry = await Registry.deploy(deployer.address);
  await registry.waitForDeployment();

  const contractAddress = await registry.getAddress();
  console.log("Deployed to:", contractAddress);

  const artifact   = require("../artifacts/contracts/MedicalRecordRegistry.sol/MedicalRecordRegistry.json");
  const exportData = {
    contractAddress,
    abi:        artifact.abi,
    network:    network.name,
    deployedAt: new Date().toISOString(),
  };

  const toBackend  = path.join(__dirname, "../../backend/src/main/resources/contracts");
  const toFrontend = path.join(__dirname, "../../frontend/src/contracts");

  [toBackend, toFrontend].forEach(dir => {
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(
      path.join(dir, "MedicalRecordRegistry.json"),
      JSON.stringify(exportData, null, 2)
    );
  });

  console.log("✅ ABI exported to backend and frontend.");
}

main().then(() => process.exit(0)).catch(e => { console.error(e); process.exit(1); });
```

```bash
# Geliştirme
npx hardhat node                                               # Terminal 1
npx hardhat run scripts/deploy.js --network localhost          # Terminal 2

# Sepolia
npx hardhat run scripts/deploy.js --network sepolia
```

---

## 14. Test Stratejisi

### Test Ağacı

```
test/MedicalRecordRegistry.test.js
│
├── describe("Deployment")
│   ├── ✓ systemAdmin SYSTEM_ADMIN_ROLE sahibi olmalı
│   └── ✓ Kontrat pause durumunda olmamalı
│
├── describe("RBAC")
│   ├── ✓ SYSTEM_ADMIN doktoru kayıt edebilmeli
│   ├── ✓ SYSTEM_ADMIN hastayı kayıt edebilmeli
│   ├── ✗ Yetkisiz adres doktor kayıt edemez → revert
│   └── ✗ Yetkisiz adres hasta kayıt edemez → revert
│
├── describe("addRecord()")
│   ├── ✓ SYSTEM_ADMIN, yetkili doktor adına kayıt ekleyebilmeli
│   ├── ✓ uploadedBy = actualDoctorAddress olmalı (sistem cüzdanı değil!)
│   ├── ✓ RecordAdded event emit edilmeli, doğru args ile
│   ├── ✗ Kayıtsız doktor adresi → revert
│   ├── ✗ Erişim izni olmayan doktor → revert
│   ├── ✗ Duplicate hash → revert
│   └── ✗ Pause modunda → revert
│
├── describe("addRecordVersion()")
│   ├── ✓ Geçerli previousHash ile yeni versiyon eklenebilmeli
│   ├── ✓ previousHash alanı doğru set edilmeli
│   └── ✗ Zincirde olmayan previousHash → revert
│
├── describe("grantAccess() / revokeAccess()")
│   ├── ✓ Erişim verilebilmeli, AccessGranted emit edilmeli
│   ├── ✓ Erişim geri alınabilmeli, AccessRevoked emit edilmeli
│   ├── ✗ Kayıtsız hasta → revert
│   └── ✗ DOCTOR_ROLE olmayan adrese erişim → revert
│
├── describe("verifyRecord()")
│   ├── ✓ Yazılan hash: exists=true, isValid=true
│   ├── ✓ Geçersiz kılınan kayıt: exists=true, isValid=false
│   └── ✓ Hiç yazılmamış hash: exists=false
│
└── describe("Pause")
    ├── ✓ SYSTEM_ADMIN pause/unpause yapabilmeli
    ├── ✗ Pause'da addRecord → revert
    └── ✗ Pause'da grantAccess → revert
```

### Anahtar Test Örüntüleri (Ethers.js v6)

```javascript
// uploadedBy kontrolü — en kritik test
it("uploadedBy, actualDoctorAddress olmalı, sistem cüzdanı değil", async function () {
  // Arrange
  const patientId  = ethers.id("patient-001");
  const recordHash = ethers.id("sha256-file-hash");
  const recordType = ethers.id("LAB");

  // systemAdmin doktor adına çağırıyor
  await expect(
    registry.connect(systemAdmin).addRecord(patientId, recordHash, recordType, doctor.address)
  )
    .to.emit(registry, "RecordAdded")
    .withArgs(patientId, recordHash, doctor.address, anyValue, recordType);

  const record = await registry.getRecord(patientId, 0);
  expect(record.uploadedBy).to.equal(doctor.address);
  expect(record.uploadedBy).to.not.equal(systemAdmin.address);
});

// Versioning testi
it("previousHash zinciri doğru kurulmalı", async function () {
  const hashV1 = ethers.id("file-v1");
  const hashV2 = ethers.id("file-v2");

  await registry.connect(systemAdmin).addRecord(patientId, hashV1, recordType, doctor.address);
  await registry.connect(systemAdmin).addRecordVersion(patientId, hashV2, recordType, hashV1, doctor.address);

  const v2 = await registry.getRecord(patientId, 1);
  expect(v2.previousHash).to.equal(hashV1);
});

// Revert testi
it("kayıtsız doktor adresi ile addRecord → revert", async function () {
  await expect(
    registry.connect(systemAdmin).addRecord(patientId, recordHash, recordType, stranger.address)
  ).to.be.revertedWith("Not a registered doctor");
});
```

### Çalıştırma

```bash
npx hardhat test
REPORT_GAS=true npx hardhat test
npx hardhat coverage
```

---

## 15. Backend Entegrasyon Özeti

Detaylı rehber için → `backend_structure_advice.md`

```
Spring Boot Sorumluluğu:
  ✓ JWT ile kimlik doğrulama
  ✓ Dosyayı PostgreSQL'e kaydetme
  ✓ SHA-256(dosya_bytes) → recordHash
  ✓ keccak256(UUID + SALT) → patientId
  ✓ Web3j ile kontrat çağrısı (actualDoctorAddress JWT'den)
  ✓ TX hash'ini PostgreSQL'e kaydetme

Spring Boot Yapmaz:
  ✗ Gerçek tıbbi veriyi zincire yazmaz
  ✗ actualDoctorAddress'i kullanıcı inputundan doğrudan almaz
  ✗ Private key'i kaynak kodda saklamaz
```

---

## 16. Geliştirme Roadmap

### Faz 1 — Blockchain (Şu An)
- [ ] `npm init` + bağımlılıklar
- [ ] `MedicalRecordRegistry.sol` yazımı
- [ ] Tüm test senaryoları (özellikle RBAC + event)
- [ ] Deploy scripti + ABI auto-export
- [ ] Localhost Hardhat node'da doğrulama

### Faz 2 — Entegrasyon
- [ ] Member 1 ile `addRecord` + `verifyRecord` entegrasyonu
- [ ] Member 3 ile doğrulama ekranı entegrasyonu
- [ ] Sepolia testnet'e deploy
- [ ] End-to-end test

---

## Ekip Notları

> **Member 1 (Backend):** Deploy sonrası `MedicalRecordRegistry.json` → `backend/src/main/resources/contracts/` altında hazır. Ayrıntılı entegrasyon kılavuzu: `backend_structure_advice.md`

> **Member 3 (Frontend):** Deploy sonrası `MedicalRecordRegistry.json` → `frontend/src/contracts/` altında hazır. Frontend sadece `verifyRecord` gibi view fonksiyonları doğrudan çağırabilir. `addRecord` gibi state-changing çağrılar **her zaman backend üzerinden** yapılır.

> **Tüm Ekip:** `CONTRACT_ADDRESS`'i asla hard-code etmeyin; JSON dosyasından okuyun. Hardhat node yeniden başlatıldığında adres değişir; deploy scriptini tekrar çalıştırın.

---

*Sorular için blockchain branch'indeki PR'lara yorum bırakın.*
