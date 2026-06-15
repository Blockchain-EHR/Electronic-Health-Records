# Blockchain Tarafı — Güncel Durum

**Son güncelleme:** 2026-06-14  
**Branch:** feature/blockchain  
**Durum:** Faz 1 tamamlandı — tüm testler yeşil

---

## Tamamlanan Adımlar

### Adım 1 — Hardhat Proje Kurulumu
- `blockchain/` klasöründe npm projesi başlatıldı
- Bağımlılıklar yüklendi:
  - `hardhat@^2.28.6` (Hardhat v3 ile toolbox uyumsuzluğu nedeniyle v2 kullanıldı)
  - `@nomicfoundation/hardhat-toolbox@^3.0.0`
  - `@openzeppelin/contracts@^5.6.1`
  - `dotenv@^17.4.2`
- **Not:** OpenZeppelin v5 import yolları v4'ten farklı; `security/` yerine `utils/` altında. Solidity versiyonu bu nedenle `0.8.20` olarak belirlendi.

### Adım 2 — Konfigürasyon Dosyaları
- `hardhat.config.js` — Solidity 0.8.20, optimizer (runs: 200), network tanımları (hardhat / localhost / sepolia)
- `.env.example` — `DEPLOYER_PRIVATE_KEY`, `SEPOLIA_RPC_URL`, `REPORT_GAS` şablonu
- `.gitignore` — `node_modules/`, `artifacts/`, `cache/`, `.env`, `deployments/`, `typechain-types/`
- `package.json` scriptleri — `npm test`, `npm run deploy:local`, `npm run deploy:sepolia`, `npm run node`

### Adım 3 — Smart Contract: `contracts/MedicalRecordRegistry.sol`
- OpenZeppelin `AccessControl` + `Pausable` + `ReentrancyGuard` kalıtımı
- 3 rol sabiti: `SYSTEM_ADMIN_ROLE`, `DOCTOR_ROLE`, `PATIENT_ROLE`
- `MedicalRecord` struct (6 alan)
- 5 storage mapping
- 8 event (indexed parametreler dahil)
- **Backend Relayer Pattern** — `addRecord()` ve diğer yazma fonksiyonları `actualDoctorAddress` parametresi alır; `uploadedBy` = doktorun adresi, sistem cüzdanı değil
- Tüm state-changing fonksiyonlar `onlyRole(SYSTEM_ADMIN_ROLE) whenNotPaused` ile korunuyor
- `require` sırası: doktor kaydı → hasta kaydı → erişim izni → duplicate hash (semantik olarak doğru sıra)

### Adım 4 — Interface: `contracts/interfaces/IMedicalRecordRegistry.sol`
- Tüm public fonksiyon ve event imzaları, gövdesiz
- Test mock'ları ve ilerideki kontrat genişletmeleri için kullanılabilir

### Adım 5 — Test Yardımcıları: `test/helpers/testUtils.js`
- `deployContract()` — kontratı deploy eder, tüm signers döner
- `registerDoctorHelper()`, `registerPatientHelper()`, `grantAccessHelper()` — tekrarlayan setup'ları DRY tutar
- `makePatientId()`, `makeRecordHash()`, `makeRecordType()` — `ethers.id()` kısayolları

### Adım 6 — Test Dosyası: `test/MedicalRecordRegistry.test.js`
- 7 `describe` bloğu, **37 test senaryosu**
- Tüm testler yeşil (`37 passing`)
- Kapsanan senaryolar:
  - Deployment (3 test)
  - RBAC — registerDoctor / removeDoctor / registerPatient yetki kontrolleri (6 test)
  - addRecord() — uploadedBy kritik testi dahil (8 test)
  - addRecordVersion() — previousHash zinciri (4 test)
  - grantAccess() / revokeAccess() — erişim yönetimi (5 test)
  - verifyRecord() — 3 senaryo: exists+valid / exists+invalid / not exists (3 test)
  - invalidateRecord() — yükleyen doktor kontrolü (3 test)
  - Pause — pause/unpause yetkilendirme ve state kontrolleri (5 test)

### Adım 7 — Deploy Scripti: `scripts/deploy.js`
- Kontratı seçilen ağa deploy eder
- `deployer.address`'i constructor'a `systemAdmin` olarak geçer
- ABI + `contractAddress` + `network` + `deployedAt` bilgisini JSON olarak iki yere kopyalar:
  - `../../backend/src/main/resources/contracts/MedicalRecordRegistry.json`
  - `../../frontend/src/contracts/MedicalRecordRegistry.json`

---

## Mevcut Dosya Yapısı

```
blockchain/
├── contracts/
│   ├── MedicalRecordRegistry.sol       ✅
│   └── interfaces/
│       └── IMedicalRecordRegistry.sol  ✅
├── scripts/
│   └── deploy.js                       ✅
├── test/
│   ├── MedicalRecordRegistry.test.js   ✅ (37/37 passing)
│   └── helpers/
│       └── testUtils.js                ✅
├── .env.example                        ✅
├── .gitignore                          ✅
├── hardhat.config.js                   ✅
└── package.json                        ✅
```

---

## Önemli Kararlar ve Notlar

| Konu | Karar | Neden |
|---|---|---|
| Hardhat versiyonu | v2.28.6 | Hardhat v3 ile `@nomicfoundation/hardhat-toolbox` uyumsuz |
| OpenZeppelin versiyonu | v5.6.1 | npm latest; import yolları `utils/` altında |
| Solidity versiyonu | 0.8.20 | OpenZeppelin v5 minimum gereksinimi |
| require sırası | doktor → hasta → erişim → hash | Anlamlı hata mesajları için semantik sıra |

---

## Sıradaki Adımlar (Faz 2)

- [ ] Member 1 (Backend): `deploy.js` çalıştırıldığında backend/frontend'e JSON otomatik kopyalanacak → web3j generate ile `MedicalRecordRegistry.java` üretilecek
- [ ] Member 3 (Frontend): `blockchainReader.js` → `verifyRecord` view call entegrasyonu
- [ ] Sepolia testnet'e deploy (Alchemy/Infura RPC URL + test ETH gerekli)
- [ ] End-to-end test (localhost → Sepolia)

---

## Yerel Geliştirme — Hızlı Başlangıç

```bash
# Terminal 1 — Hardhat node başlat
cd blockchain
npm run node

# Terminal 2 — Kontratı deploy et (JSON'lar backend ve frontend'e kopyalanır)
npm run deploy:local

# Testleri çalıştır
npm test
```
