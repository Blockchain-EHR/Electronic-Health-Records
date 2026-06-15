# 📁 Proje Dosya Yapısı — Tam Referans

**Proje:** Blockchain Tabanlı Sağlık Kayıt Sistemi  
**Yapı:** Monorepo — tek GitHub reposu, üç ana klasör  
**Kural:** Bu dosyayı okuyan herkes hangi dosyayı yazacağını, ne iş yapacağını ve başka hangi dosyalarla konuştuğunu bilmelidir.

---

## Sorumluluk Haritası

| Klasör | Sorumlu | Teknoloji |
|---|---|---|
| `/blockchain` | **Member 2** | Solidity, Hardhat, Ethers.js |
| `/backend` | **Member 1** | Spring Boot, Web3j, PostgreSQL |
| `/frontend` | **Member 3** | React, Ethers.js (read-only) |

---

## Tam Dizin Ağacı

```
root/
│
├── blockchain/
│   ├── contracts/
│   │   ├── MedicalRecordRegistry.sol
│   │   └── interfaces/
│   │       └── IMedicalRecordRegistry.sol
│   ├── scripts/
│   │   └── deploy.js
│   ├── test/
│   │   ├── MedicalRecordRegistry.test.js
│   │   └── helpers/
│   │       └── testUtils.js
│   ├── .env.example
│   ├── .gitignore
│   ├── hardhat.config.js
│   └── package.json
│
├── backend/
│   ├── src/main/java/com/project/
│   │   ├── config/
│   │   │   ├── BlockchainConfig.java
│   │   │   └── SecurityConfig.java
│   │   ├── constant/
│   │   │   └── RecordType.java
│   │   ├── contract/
│   │   │   └── MedicalRecordRegistry.java        ← web3j generate ile üretilir
│   │   ├── controller/
│   │   │   ├── AuthController.java
│   │   │   ├── MedicalRecordController.java
│   │   │   └── AccessController.java
│   │   ├── dto/
│   │   │   ├── request/
│   │   │   │   ├── AddRecordRequest.java
│   │   │   │   ├── GrantAccessRequest.java
│   │   │   │   └── RegisterUserRequest.java
│   │   │   └── response/
│   │   │       ├── AddRecordResponse.java
│   │   │       ├── VerificationResponse.java
│   │   │       └── RecordListResponse.java
│   │   ├── exception/
│   │   │   ├── BlockchainException.java
│   │   │   └── GlobalExceptionHandler.java
│   │   ├── model/
│   │   │   ├── User.java
│   │   │   └── MedicalRecord.java
│   │   ├── repository/
│   │   │   ├── UserRepository.java
│   │   │   └── MedicalRecordRepository.java
│   │   └── service/
│   │       ├── AuthService.java
│   │       ├── MedicalRecordService.java
│   │       ├── AccessControlService.java
│   │       ├── blockchain/
│   │       │   ├── ContractLoaderService.java
│   │       │   ├── RecordBlockchainService.java
│   │       │   ├── AccessBlockchainService.java
│   │       │   └── VerificationService.java
│   │       └── hash/
│   │           ├── PatientIdService.java
│   │           └── RecordHashService.java
│   └── src/main/resources/
│       ├── application.properties
│       ├── application-dev.properties
│       ├── application-secret.properties         ← .gitignore'da
│       └── contracts/
│           └── MedicalRecordRegistry.json        ← deploy.js otomatik kopyalar
│
└── frontend/
    ├── src/
    │   ├── api/
    │   │   └── apiClient.js
    │   ├── components/
    │   │   ├── auth/
    │   │   │   ├── LoginForm.jsx
    │   │   │   └── RegisterForm.jsx
    │   │   ├── doctor/
    │   │   │   ├── DoctorDashboard.jsx
    │   │   │   ├── UploadRecord.jsx
    │   │   │   └── PatientRecordList.jsx
    │   │   ├── patient/
    │   │   │   ├── PatientDashboard.jsx
    │   │   │   ├── MyRecords.jsx
    │   │   │   └── AccessManagement.jsx
    │   │   └── shared/
    │   │       ├── VerifyRecord.jsx
    │   │       └── Navbar.jsx
    │   ├── contracts/
    │   │   └── MedicalRecordRegistry.json        ← deploy.js otomatik kopyalar
    │   ├── hooks/
    │   │   └── useVerifyRecord.js
    │   ├── pages/
    │   │   ├── LoginPage.jsx
    │   │   ├── DoctorPage.jsx
    │   │   └── PatientPage.jsx
    │   └── utils/
    │       └── blockchainReader.js
    └── package.json
```

---

## `/blockchain` — Member 2

### `package.json`
Hardhat projesinin bağımlılık listesi.

```
Yüklenen paketler:
  hardhat                           → Geliştirme ortamı
  @nomicfoundation/hardhat-toolbox  → Test, coverage, gas reporter hepsi bir arada
  @openzeppelin/contracts           → AccessControl, Pausable, ReentrancyGuard
  dotenv                            → .env dosyasını okur
```

Önemli script'ler: `npm test`, `npm run deploy:local`, `npm run deploy:sepolia`

---

### `hardhat.config.js`
Hardhat'ın ana konfigürasyon dosyası.

```
Tanımlar:
  solidity version → "0.8.19" + optimizer (runs: 200)
  networks:
    hardhat   → chainId: 31337 (varsayılan test ortamı)
    localhost → http://127.0.0.1:8545  (npx hardhat node ile ayağa kalkar)
    sepolia   → RPC URL + deployer private key (.env'den)
  gasReporter → REPORT_GAS=true olunca test sırasında gas kullanımı gösterir
```

---

### `.env.example`
`.env` dosyasının şablonu. Bu dosya git'e girer; `.env` girmez.

```
İçerik:
  DEPLOYER_PRIVATE_KEY=   → Deploy ve test için Ethereum private key
  SEPOLIA_RPC_URL=        → Alchemy veya Infura Sepolia endpoint'i
  REPORT_GAS=             → true yazılırsa test sonrası gas raporu çıkar
```

---

### `.gitignore`
```
node_modules/   → npm install ile yeniden oluşur
artifacts/      → compile ile yeniden oluşur
cache/          → compile ile yeniden oluşur
deployments/    → deploy sonrası oluşur, commit'e gerek yok
.env            → private key içerir, asla commit'e girmez
```

---

### `contracts/MedicalRecordRegistry.sol`
Projenin tek akıllı sözleşmesi. Tüm iş mantığı burada.

```
Kalıtım:
  AccessControl    → RBAC (rol tabanlı erişim kontrolü)
  Pausable         → Emergency durdurma mekanizması
  ReentrancyGuard  → Tekrar giriş saldırısı koruması

Roller:
  SYSTEM_ADMIN_ROLE → Spring Boot backend cüzdanı
  DOCTOR_ROLE       → Kayıtlı doktorların Ethereum adresleri
  PATIENT_ROLE      → Gelecek kullanım için rezerve

Struct — MedicalRecord:
  bytes32 recordHash    → SHA-256(dosya_içeriği) — backend hesaplar
  address uploadedBy    → Gerçek doktorun adresi (actualDoctorAddress)
  uint256 timestamp     → block.timestamp
  bool    isValid       → false = soft-delete
  bytes32 recordType    → keccak256("LAB") | keccak256("PRESCRIPTION") vb.
  bytes32 previousHash  → 0x00 = yeni kayıt | eski hash = güncelleme

Storage:
  mapping(bytes32 => MedicalRecord[])              patientRecords
  mapping(bytes32 => mapping(address => bool))     accessPermissions
  mapping(bytes32 => bool)                         recordHashExists
  mapping(bytes32 => uint256)                      recordCount
  mapping(bytes32 => address)                      patientAddresses

Fonksiyonlar (SYSTEM_ADMIN_ROLE gerektirir):
  registerDoctor(address)
  removeDoctor(address)
  registerPatient(bytes32 patientId, address)
  addRecord(bytes32, bytes32, bytes32, address actualDoctorAddress)
  addRecordVersion(bytes32, bytes32, bytes32, bytes32 previousHash, address)
  invalidateRecord(bytes32, uint256, address)
  grantAccess(bytes32, address)
  revokeAccess(bytes32, address)
  pause() / unpause()

Fonksiyonlar (view — gas yok):
  getRecord(bytes32, uint256) → MedicalRecord
  getRecordCount(bytes32) → uint256
  verifyRecord(bytes32, bytes32) → (exists, isValid, timestamp, uploadedBy)
  hasAccess(bytes32, address) → bool
  isDoctor(address) → bool

Events:
  RecordAdded(patientId, recordHash, uploadedBy, timestamp, recordType)
  RecordVersionAdded(patientId, newHash, previousHash, uploadedBy, timestamp)
  RecordInvalidated(patientId, recordIndex, invalidatedBy)
  AccessGranted(patientId, doctor, timestamp)
  AccessRevoked(patientId, doctor, timestamp)
  DoctorRegistered(doctorAddress, timestamp)
  PatientRegistered(patientId, patientAddress)

Kritik tasarım kararı — Backend Relayer Pattern:
  addRecord() fonksiyonu onlyRole(SYSTEM_ADMIN_ROLE) ile korunur.
  Backend sistem cüzdanıyla TX gönderir; gerçek doktor adresini
  actualDoctorAddress parametresiyle iletir.
  Kontrat içinde hasRole(DOCTOR_ROLE, actualDoctorAddress) kontrolü yapılır.
  → msg.sender paradoksu bu şekilde çözülür.
```

---

### `contracts/interfaces/IMedicalRecordRegistry.sol`
`MedicalRecordRegistry.sol`'un interface tanımı.

```
Amacı:
  - Test mock'larında kullanılır
  - Fonksiyon imzaları bir arada görülür
  - İleride başka kontratlar bu interface'i implement edebilir
İçerik: Tüm public fonksiyonların ve event'lerin imzaları (gövdesiz)
```

---

### `scripts/deploy.js`
Kontratı seçilen ağa deploy eden ve ABI'yi ekibe dağıtan script.

```
Sırayla yaptığı işler:
  1. Signer'ı al (deployer cüzdanı)
  2. MedicalRecordRegistry kontratını deploy et (constructor arg: deployer.address)
  3. waitForDeployment() ile onay bekle
  4. artifacts/ altından ABI'yi oku
  5. { contractAddress, abi, network, deployedAt } nesnesini oluştur
  6. Bu nesneyi JSON olarak şuraya kopyala:
       ../backend/src/main/resources/contracts/MedicalRecordRegistry.json
       ../frontend/src/contracts/MedicalRecordRegistry.json

Çalıştırma:
  npx hardhat run scripts/deploy.js --network localhost
  npx hardhat run scripts/deploy.js --network sepolia

Sonrası:
  Backend ve frontend artık güncel ABI ve adrese sahiptir.
  Hardhat node yeniden başlatıldığında bu script tekrar çalıştırılmalıdır.
```

---

### `test/MedicalRecordRegistry.test.js`
Kontratın tüm test senaryoları. Chai + Mocha + Ethers.js v6.

```
Test grupları:

  describe("Deployment")
    → systemAdmin SYSTEM_ADMIN_ROLE + DEFAULT_ADMIN_ROLE sahibi mi?
    → Kontrat pause'da değil mi?

  describe("RBAC")
    → registerDoctor / removeDoctor yetki kontrolleri
    → registerPatient yetki kontrolleri
    → Yetkisiz çağrılar revert mı ediyor?

  describe("addRecord()")
    → uploadedBy = actualDoctorAddress (sistem cüzdanı değil!) ← EN KRİTİK TEST
    → RecordAdded event doğru arg'larla emit mi ediliyor?
    → Kayıtsız doktor → revert
    → Erişim izni olmayan doktor → revert
    → Duplicate hash → revert
    → Pause modunda → revert

  describe("addRecordVersion()")
    → previousHash alanı doğru set ediliyor mu?
    → Zincirde olmayan previousHash → revert

  describe("grantAccess() / revokeAccess()")
    → AccessGranted / AccessRevoked event'leri
    → Kayıtsız hasta için → revert
    → DOCTOR_ROLE olmayan adrese → revert

  describe("verifyRecord()")
    → exists=true, isValid=true (normal kayıt)
    → exists=true, isValid=false (invalidate edilmiş)
    → exists=false (hiç yazılmamış)

  describe("Pause")
    → Pause'da addRecord → revert
    → Pause'da grantAccess → revert
```

---

### `test/helpers/testUtils.js`
Test dosyasında tekrar eden işlemleri DRY tutan yardımcı fonksiyonlar.

```
İçerik:
  deployContract()          → Kontratı test ortamına deploy eder, signers döner
  registerDoctorHelper()    → Doktor kayıt işlemini tek satıra indirir
  registerPatientHelper()   → Hasta kayıt işlemini tek satıra indirir
  grantAccessHelper()       → Erişim verme işlemini tek satıra indirir
  makePatientId(str)        → ethers.id(str) kısayolu
  makeRecordHash(str)       → ethers.id(str) kısayolu
  makeRecordType(str)       → ethers.id(str) kısayolu
```

---

## `/backend` — Member 1

### `src/main/resources/contracts/MedicalRecordRegistry.json`
`deploy.js` tarafından otomatik kopyalanır. Elle düzenlenmez.

```
İçerik:
  contractAddress → Deploy edilen kontratın Ethereum adresi
  abi             → Fonksiyon ve event tanımları (Web3j wrapper üretimi için)
  network         → "localhost" veya "sepolia"
  deployedAt      → Deploy timestamp

Kullanımı:
  ContractLoaderService.java bu dosyadan adresi okur.
  web3j generate komutu bu dosyadan Java wrapper üretir.
```

---

### `src/main/resources/application.properties`
Spring Boot genel konfigürasyon. Git'e girer; hassas değer içermez.

```
İçerik:
  server.port
  spring.datasource.url / username / password
  blockchain.network.http-url  → http://localhost:8545
  blockchain.network.chain-id  → 31337
  blockchain.contract.abi-path → classpath:contracts/MedicalRecordRegistry.json
  blockchain.gas.limit         → 300000
  jwt.secret (buraya da koyabilirsin ama secret'ta daha iyi)
```

---

### `src/main/resources/application-secret.properties`
Hassas değerler. **Git'e girmez; .gitignore'a eklenir.**

```
İçerik:
  blockchain.wallet.private-key  → Sistem cüzdanı private key (0x ile başlar)
  blockchain.patient-id.salt     → keccak256(uuid + SALT) için gizli anahtar
                                   Minimum 32 karakter. Asla değiştirilmez.
```

---

### `src/main/resources/application-dev.properties`
Yerel geliştirme ortamı override'ları.

```
İçerik:
  blockchain.wallet.private-key → Hardhat'ın herkese açık test private key'i
  blockchain.patient-id.salt    → "dev-salt-only"
  spring.jpa.show-sql           → true (debug için)
```

---

### `config/BlockchainConfig.java`
Web3j bean'lerini Spring context'e kaydeder.

```
Ürettiği Bean'ler:
  Web3j web3j()
    → HttpService(rpcUrl) ile Ethereum node'a bağlanır
    → HTTP; TX gönderme ve view call'lar için

  Credentials credentials()
    → Credentials.create(privateKey)
    → Tüm TX'leri imzalayan sistem cüzdanı

  ContractGasProvider gasProvider()
    → StaticGasProvider(GAS_PRICE, GAS_LIMIT)
    → Localhost için sabit gas; Sepolia'da güncellenebilir
```

---

### `config/SecurityConfig.java`
Spring Security JWT konfigürasyonu. Blockchain ile doğrudan ilgisi yok.

```
Yapılandırdığı şeyler:
  - JWT filter zinciri
  - /api/auth/** → herkese açık
  - /api/records/** → DOCTOR veya PATIENT rolü gerektirir
  - /api/access/** → PATIENT rolü gerektirir
  - /api/admin/** → ADMIN rolü gerektirir
```

---

### `constant/RecordType.java`
Tıbbi kayıt türleri için enum. Kontrat ile senkronize.

```
Değerler:
  LAB, PRESCRIPTION, IMAGING, PATHOLOGY, SURGERY, CONSULTATION

Kritik metot:
  toBytes32() → Hash.sha3(name().getBytes())
  → Solidity tarafında keccak256("LAB") ile aynı sonucu verir
  → addRecord() fonksiyonuna bu değer gönderilir
```

---

### `contract/MedicalRecordRegistry.java`
`web3j generate` komutu ile MedicalRecordRegistry.json'dan otomatik üretilir.

```
Üretim komutu:
  web3j generate hardhat \
    -a src/main/resources/contracts/MedicalRecordRegistry.json \
    -o src/main/java \
    -p com.project.contract

Ne içerir:
  - Her Solidity fonksiyonu için type-safe Java metodu
  - Her Event için Response nesnesi ve Flowable

Ne zaman yeniden üretilir:
  - deploy.js her çalıştırıldıktan sonra (ABI değiştiyse)
  - Kontrat yeni fonksiyon aldıysa

BU DOSYAYI ELLE DÜZENLEME.
```

---

### `controller/AuthController.java`
Kayıt ve giriş endpoint'leri.

```
POST /api/auth/register
  → Body: { username, password, role (DOCTOR | PATIENT), walletAddress }
  → AuthService.register() çağırır
  → Kullanıcı DOCTOR ise: RecordBlockchainService.registerDoctor() de çağırır
  → Kullanıcı PATIENT ise: RecordBlockchainService.registerPatient() de çağırır
  → JWT döner

POST /api/auth/login
  → Body: { username, password }
  → JWT döner
```

---

### `controller/MedicalRecordController.java`
Tıbbi kayıt CRUD endpoint'leri.

```
POST /api/v1/records
  → Multipart form: file + patientId + recordType
  → Auth: DOCTOR (JWT)
  → MedicalRecordService.addRecord() çağırır
  → Response: { recordId, transactionHash, recordHashHex }

POST /api/v1/records/{id}/version
  → Multipart form: newFile
  → Auth: DOCTOR (JWT)
  → MedicalRecordService.addRecordVersion() çağırır

POST /api/v1/records/{id}/invalidate
  → Auth: DOCTOR (JWT)
  → MedicalRecordService.invalidateRecord() çağırır

GET /api/v1/records/{id}/verify
  → VerificationService.verifyRecord() çağırır (view — gas yok)
  → Response: { exists, isValid, timestamp, uploadedBy }

GET /api/v1/records?patientId=&page=&size=
  → Auth: DOCTOR veya PATIENT (JWT)
  → Sayfalı kayıt listesi döner
```

---

### `controller/AccessController.java`
Hasta ↔ Doktor erişim yönetimi endpoint'leri.

```
POST /api/v1/access/grant
  → Body: { doctorWalletAddress }
  → Auth: PATIENT (JWT) — hasta kendi adına erişim verir
  → AccessControlService.grantAccess() çağırır

DELETE /api/v1/access/revoke
  → Body: { doctorWalletAddress }
  → Auth: PATIENT (JWT)
  → AccessControlService.revokeAccess() çağırır
```

---

### `model/User.java`
Hem doktor hem hasta bu entity ile temsil edilir.

```
Alanlar:
  Long id
  String username
  String passwordHash
  String walletAddress   → Ethereum adresi (registerDoctor/registerPatient için)
  Role role              → Enum: DOCTOR | PATIENT | ADMIN
  UUID blockchainId      → patientId hesaplaması için (PATIENT rolünde kullanılır)

İlişki:
  User (DOCTOR) → MedicalRecord (uploadedBy)
  User (PATIENT) → MedicalRecord (hasta)
```

---

### `model/MedicalRecord.java`
PostgreSQL'deki tıbbi kayıt entity'si.

```
Alanlar:
  Long id
  UUID patientUserId      → FK: User (hasta)
  UUID doctorUserId       → FK: User (doktor)
  String fileStoragePath  → Dosyanın disk/S3 yolu
  RecordType recordType
  String recordHashHex    → "0x" + 64 hex — SHA-256(dosya)
  String transactionHash  → Blockchain TX hash
  String blockchainStatus → PENDING | CONFIRMED | FAILED
  Long previousRecordId   → FK: MedicalRecord (versiyon zinciri, nullable)
  LocalDateTime createdAt
```

---

### `service/MedicalRecordService.java`
Controller ile blockchain/DB servisler arasındaki orkestrasyon katmanı.

```
Yaptığı iş:
  addRecord() içinde:
    1. JWT'den doctorWalletAddress'i doğrulayarak alır
    2. Dosyayı PostgreSQL'e PENDING olarak kaydeder
    3. RecordBlockchainService.addRecord() çağırır
    4. TX hash ile kaydı CONFIRMED'a günceller
    @Transactional(rollbackFor = Exception.class) ile sarılıdır;
    blockchain başarısız olursa DB de rollback edilir.

  verifyRecord() içinde:
    1. DB'den dosyayı çeker
    2. VerificationService.verifyRecord() çağırır
    3. DB hash'i ile zincir hash'ini karşılaştırır
    4. Sonucu döner
```

---

### `service/AccessControlService.java`
Erişim verme/alma işlemlerinin orkestrasyon katmanı.

```
Yaptığı iş:
  grantAccess() içinde:
    1. JWT'den hasta kimliğini doğrular
    2. Hedef doktorun DB'de kayıtlı olduğunu kontrol eder
    3. AccessBlockchainService.grantAccess() çağırır
    4. Erişim kaydını DB'ye yazar (opsiyonel cache)

  revokeAccess() içinde:
    1. Aynı validasyonlar
    2. AccessBlockchainService.revokeAccess() çağırır
```

---

### `service/blockchain/ContractLoaderService.java`
Web3j kontrat instance'ını yöneten servis.

```
Yaptığı iş:
  @PostConstruct:
    → MedicalRecordRegistry.json'dan contractAddress okur
    → MedicalRecordRegistry.load() ile instance oluşturur
    → contract.isValid() ile kontrat varlığını doğrular
      (false dönerse → "deploy.js çalıştırıldı mı?" mesajıyla exception)

  getContract()
    → Diğer blockchain servisleri bu metodu kullanır
```

---

### `service/blockchain/RecordBlockchainService.java`
Kayıt ekleme, versiyonlama ve iptal işlemlerini blockchain'e gönderir.

```
Metotlar:
  registerDoctor(String walletAddress)
    → contract.registerDoctor(walletAddress).send()

  registerPatient(UUID patientUUID, String walletAddress)
    → patientIdService.generate(patientUUID) ile patientId üret
    → contract.registerPatient(patientId, walletAddress).send()

  addRecord(UUID patientUUID, String doctorWallet, MultipartFile file, RecordType type)
    → patientId + recordHash üret
    → contract.addRecord(patientId, recordHash, recordType, doctorWallet).send()
    → TransactionReceipt döner

  addRecordVersion(UUID patientUUID, String doctorWallet, MultipartFile newFile,
                   RecordType type, String previousHashHex)
    → contract.addRecordVersion(...).send()

  invalidateRecord(UUID patientUUID, int recordIndex, String doctorWallet)
    → contract.invalidateRecord(patientId, recordIndex, doctorWallet).send()
```

---

### `service/blockchain/AccessBlockchainService.java`
Erişim izni işlemlerini blockchain'e gönderir.

```
Metotlar:
  grantAccess(UUID patientUUID, String doctorWallet)
    → patientIdService.generate(patientUUID) ile patientId üret
    → contract.grantAccess(patientId, doctorWallet).send()

  revokeAccess(UUID patientUUID, String doctorWallet)
    → contract.revokeAccess(patientId, doctorWallet).send()
```

---

### `service/blockchain/VerificationService.java`
Kayıt doğrulama sorgusu. TX göndermez, gas ödemez.

```
Metotlar:
  verifyRecord(UUID patientUUID, byte[] fileBytes)
    → patientId + recordHash hesapla
    → contract.verifyRecord(patientId, recordHash).call()  ← view call
    → (exists, isValid, timestamp, uploadedBy) döner
    → VerificationResponse nesnesine map'le
```

---

### `service/hash/PatientIdService.java`
PostgreSQL UUID'sini blockchain patientId'sine dönüştürür.

```
Kritik detaylar:
  generate(UUID patientUUID) → byte[] (32 byte)
    → String input = uuid.toString() + salt   ← salt ortam değişkeninden
    → return Hash.sha3(input.getBytes(UTF_8))

  Deterministik: aynı UUID + salt → her zaman aynı bytes32
  Salt DEĞİŞTİRİLMEZ: değişirse tüm mevcut patientId'ler geçersiz olur.
```

---

### `service/hash/RecordHashService.java`
Dosyanın SHA-256 hash'ini hesaplar.

```
Kritik detaylar:
  compute(MultipartFile file) → byte[] (32 byte)
    → SHA-256'yı dosyanın RAW byte stream'i üzerinden çalıştır
    → Base64 veya string üzerinden ÇALIŞTIRILMAZ (hash tutarsızlığı)

  compute(byte[] fileBytes) → byte[] (32 byte)
    → Aynı işlem, byte dizisi üzerinden

  Aynı dosya → her zaman aynı hash → verifyRecord tutarlılığı
```

---

### `exception/BlockchainException.java`
Blockchain'den gelen hataları sarmalayan unchecked exception.

```
Alanlar:
  String message
  Throwable cause

Neden önemli:
  @Transactional varsayılan olarak unchecked exception'da rollback yapar.
  BlockchainException extends RuntimeException olursa
  @Transactional(rollbackFor = Exception.class) olmadan da rollback çalışır.
```

---

### `exception/GlobalExceptionHandler.java`
`@RestControllerAdvice` ile tüm exception'ları HTTP response'a çevirir.

```
Yakalar:
  BlockchainException → 503 Service Unavailable + mesaj
  EntityNotFoundException → 404
  AccessDeniedException → 403
  MethodArgumentNotValidException → 400 + validation detayları
```

---

### `repository/MedicalRecordRepository.java`
JPA repository.

```
Özel sorgular:
  findByPatientUserId(UUID, Pageable) → sayfalı kayıt listesi
  findByRecordHashHex(String) → hash ile kayıt bulma (verifyRecord'da kullanılır)
  findByTransactionHash(String) → TX hash ile arama
```

---

## `/frontend` — Member 3

### `src/contracts/MedicalRecordRegistry.json`
`deploy.js` tarafından otomatik kopyalanır. Elle düzenlenmez.

```
Kullanımı:
  blockchainReader.js bu dosyadan contractAddress ve abi okur.
  Sadece VIEW (okuma) işlemleri için kullanılır.
  State-changing işlemler (addRecord vb.) doğrudan frontend'den YAPILMAZ.
```

---

### `src/api/apiClient.js`
Tüm backend HTTP çağrıları bu dosya üzerinden yapılır.

```
Kurulum:
  axios instance oluşturulur, baseURL set edilir
  JWT interceptor: her isteğe Authorization header ekler
  Response interceptor: 401 gelirse login'e yönlendirir

Örnek metotlar:
  uploadRecord(formData)     → POST /api/v1/records
  grantAccess(body)          → POST /api/v1/access/grant
  revokeAccess(body)         → DELETE /api/v1/access/revoke
  verifyRecord(recordId)     → GET /api/v1/records/{id}/verify
  getRecords(patientId, page)→ GET /api/v1/records?patientId=&page=
```

---

### `src/utils/blockchainReader.js`
Frontend'in blockchain ile doğrudan konuştuğu tek dosya. Sadece okuma.

```
Amaç:
  verifyRecord() gibi view fonksiyonlarını backend'e gerek duymadan çağırmak.
  State-changing fonksiyon (addRecord, grantAccess vb.) BURAYA GELMEz.

Kurulum:
  MedicalRecordRegistry.json'dan { contractAddress, abi } oku
  ethers.JsonRpcProvider ile public node'a bağlan (private key yok)
  ethers.Contract instance oluştur (read-only)

Metotlar:
  verifyRecordOnChain(patientId, recordHash) → { exists, isValid, timestamp }
  getRecordCount(patientId) → number

ÖNEMLI: Bu dosyada hiçbir private key veya credentials olmaz.
```

---

### `src/hooks/useVerifyRecord.js`
Kayıt doğrulama için React custom hook.

```
Kullanımı:
  const { verify, result, loading, error } = useVerifyRecord()

İçi:
  blockchainReader.verifyRecordOnChain() çağırır
  loading, error, result state'lerini yönetir
  Componentin direkt blockchain bağımlılığını soyutlar
```

---

### `src/components/auth/LoginForm.jsx` ve `RegisterForm.jsx`
Kimlik doğrulama formları.

```
LoginForm:
  → POST /api/auth/login
  → JWT'yi localStorage'a yazar
  → Role göre yönlendirir: DOCTOR → /doctor, PATIENT → /patient

RegisterForm:
  → Role seçimi: DOCTOR | PATIENT
  → Wallet address alanı (Ethereum adresi — kayıt için gerekli)
  → POST /api/auth/register
```

---

### `src/components/doctor/DoctorDashboard.jsx`
Doktor ana sayfası. Alt bileşenleri bir araya getirir.

```
Gösterir:
  - Hasta listesi (erişim verilen)
  - UploadRecord bileşeni
  - PatientRecordList bileşeni
```

---

### `src/components/doctor/UploadRecord.jsx`
Doktorun tıbbi kayıt yüklediği form.

```
Alanlar:
  - Hasta seçimi (dropdown)
  - Dosya seçimi (file input)
  - Kayıt türü (LAB | PRESCRIPTION | IMAGING vb.)

Submit:
  → apiClient.uploadRecord(formData) çağırır (multipart)
  → Sonuçta transactionHash gösterir
  → Başarıda "Zincire yazıldı" bildirimi
```

---

### `src/components/doctor/PatientRecordList.jsx`
Seçili hastanın kayıtlarını listeler.

```
Gösterir:
  - Kayıt türü, tarih, doktor bilgisi
  - "Doğrula" butonu → VerifyRecord bileşenini açar
  - Sayfalama (page / size ile)

Veri kaynağı:
  → GET /api/v1/records?patientId=&page=&size=
```

---

### `src/components/patient/PatientDashboard.jsx`
Hasta ana sayfası.

```
Gösterir:
  - MyRecords (kendi kayıtları)
  - AccessManagement (doktor erişim yönetimi)
```

---

### `src/components/patient/MyRecords.jsx`
Hastanın kendi kayıtlarını gördüğü ekran.

```
Gösterir:
  - Kayıt listesi (tarih, tür, doktor)
  - Her kayıt için "Doğrula" butonu
  - "Geçersiz kıl" butonu (kendi kaydını iptal edebilir mi — tartışılır)

Veri kaynağı:
  → GET /api/v1/records (JWT'den hasta otomatik belirlenir)
```

---

### `src/components/patient/AccessManagement.jsx`
Hastanın doktorlara erişim yönettiği ekran.

```
Gösterir:
  - Erişim verilen doktorlar listesi
  - "Erişim Ver" butonu (doktor adresi input'u ile)
  - "Erişimi Geri Al" butonu

Çağrılar:
  → POST /api/v1/access/grant
  → DELETE /api/v1/access/revoke
```

---

### `src/components/shared/VerifyRecord.jsx`
Herhangi bir kayıt için blockchain doğrulama modalı.

```
Props: recordId, recordHashHex

Çalışma şekli:
  1. useVerifyRecord hook'u ile blockchainReader.verifyRecordOnChain() çağırır
  2. Sonucu gösterir:
       ✅ Doğrulandı — exists: true, isValid: true
       ⚠️ Geçersiz kılınmış — isValid: false
       ❌ Zincirde bulunamadı — exists: false

Bu bileşen herhangi bir listede "Doğrula" butonu ile açılır.
```

---

## Dosyalar Arası Kritik Bağımlılıklar

```
deploy.js
  └── üretir → MedicalRecordRegistry.json (blockchain/artifacts)
       ├── kopyalar → backend/src/main/resources/contracts/
       │               └── okur → ContractLoaderService.java
       │               └── okur → web3j generate → MedicalRecordRegistry.java
       └── kopyalar → frontend/src/contracts/
                       └── okur → blockchainReader.js

PatientIdService.java
  └── kullanır → application-secret.properties (SALT)
  └── üretir → patientId (bytes32)
  └── gönderir → MedicalRecordRegistry.sol.addRecord()

RecordHashService.java
  └── alır → MultipartFile (raw bytes)
  └── üretir → recordHash (SHA-256, bytes32)
  └── gönderir → MedicalRecordRegistry.sol.addRecord()

MedicalRecordService.java
  └── @Transactional → PostgreSQL + Blockchain atomikliği
  └── çağırır → RecordBlockchainService → contract.addRecord()
  └── kaydeder → transactionHash → MedicalRecordRepository

blockchainReader.js (frontend)
  └── okur → MedicalRecordRegistry.json (contractAddress + abi)
  └── bağlanır → Hardhat Node veya Sepolia (read-only)
  └── çağırır → verifyRecord() (view, gas yok)
```

---

## Geliştirme Sırası (Önerilen)

```
1. Member 2: Hardhat kurulumu + MedicalRecordRegistry.sol
2. Member 2: Testler → npx hardhat test (hepsi yeşil)
3. Member 2: deploy.js → npx hardhat node + deploy:local
   → JSON dosyaları backend ve frontend'e kopyalanır
4. Member 1: web3j generate → MedicalRecordRegistry.java üretilir
5. Member 1: BlockchainConfig + ContractLoaderService (bağlantı testi)
6. Member 1: RecordBlockchainService + VerificationService
7. Member 1: Controller'lar + endpoint testleri
8. Member 3: apiClient.js + blockchainReader.js
9. Member 3: Component'lar
10. Tüm Ekip: End-to-end senaryo testi (localhost → Sepolia)
```

---

*Bu dosyayı güncel tutun. Bir dosyanın sorumluluğu değişirse burası da güncellenir.*
