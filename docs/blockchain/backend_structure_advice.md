# 🔧 Backend — Blockchain Entegrasyon Rehberi

**Hazırlayan:** Member 2 — Blockchain Developer  
**Hedef:** Member 1 — Backend Developer  
**Kapsam:** Proje kapsamına göre sadeleştirilmiş, uygulanabilir rehber

---

## İçindekiler

1. [Backend'in Blockchain'deki Rolü](#1-backendin-blockchaindeki-rolü)
2. [Güvenlik Kuralları](#2-güvenlik-kuralları)
3. [Maven Bağımlılıkları](#3-maven-bağımlılıkları)
4. [Konfigürasyon](#4-konfigürasyon)
5. [Sistem Cüzdanı Kurulumu](#5-sistem-cüzdanı-kurulumu)
6. [Hash Üretimi](#6-hash-üretimi)
7. [Web3j Konfigürasyon Bean'leri](#7-web3j-konfigürasyon-beanler)
8. [Kontrat Wrapper Üretimi](#8-kontrat-wrapper-üretimi)
9. [Kontrat Fonksiyonlarını Çağırma](#9-kontrat-fonksiyonlarını-çağırma)
10. [Blockchain Servis Katmanı](#10-blockchain-servis-katmanı)
11. [API Endpoint Tasarımı](#11-api-endpoint-tasarımı)
12. [PostgreSQL Şema Önerileri](#12-postgresql-şema-önerileri)
13. [Yerel Geliştirme Ortamı](#13-yerel-geliştirme-ortamı)
14. [Sık Yapılan Hatalar](#14-sık-yapılan-hatalar)

---

## 1. Backend'in Blockchain'deki Rolü

Spring Boot bu sistemde iki iş yapıyor:

```
┌──────────────────────────────────────────────┐
│             SPRING BOOT                       │
│                                              │
│  Katman 1 — Klasik                           │
│  • JWT kimlik doğrulama                      │
│  • Dosya upload / download                   │
│  • PostgreSQL CRUD                           │
│                                              │
│  Katman 2 — Blockchain Köprüsü (YENİ)        │
│  • SHA-256(dosya) = recordHash               │
│  • keccak256(UUID + SALT) = patientId        │
│  • Web3j ile kontrat çağrısı                 │
│  • TX hash'ini PostgreSQL'e kaydetme         │
└──────────────────────────────────────────────┘
         │ JSON-RPC (HTTP)
         ▼
[Hardhat Node / Sepolia]
[MedicalRecordRegistry.sol]
```

### Hangi Olayda Hangi Kontrat Fonksiyonu Çağrılır?

| Tetikleyici | Kontrat Fonksiyonu | Kilit Parametre |
|---|---|---|
| Yeni doktor kaydı | `registerDoctor()` | `doctorWalletAddress` |
| Yeni hasta kaydı | `registerPatient()` | `patientId`, `patientWalletAddress` |
| Doktora erişim ver | `grantAccess()` | `patientId`, `doctorWalletAddress` |
| Erişimi geri al | `revokeAccess()` | `patientId`, `doctorWalletAddress` |
| Tıbbi kayıt yükle | `addRecord()` | `patientId`, `recordHash`, `recordType`, `doctorWalletAddress` |
| Kayıt güncelle | `addRecordVersion()` | yukarıdakiler + `previousHash` |
| Kayıt iptal et | `invalidateRecord()` | `patientId`, `recordIndex`, `doctorWalletAddress` |
| Kayıt doğrula | `verifyRecord()` *(view)* | `patientId`, `recordHash` |

---

## 2. Güvenlik Kuralları

```
KURAL 1 — PRIVATE KEY KAYNAK KODDA OLMAZ
  ✗ String key = "0xabc...";         ← asla
  ✓ @Value("${blockchain.wallet.private-key}")  ← properties'ten

KURAL 2 — GERÇEK TIBBİ VERİ ZİNCİRE GİTMEZ
  ✗ contract.addRecord(..., teşhisMetni)
  ✓ contract.addRecord(..., sha256Hash)

KURAL 3 — actualDoctorAddress KULLANICI INPUTUNDAN GELMEz
  ✗ String addr = request.getParam("doctorAddress");  ← enjeksiyon
  ✓ String addr = jwtService.getWalletAddress(token); ← doğrulanmış

KURAL 4 — BLOCKCHAIN BAŞARISIZSA DB DE GERİ ALINMALI
  Blockchain TX revert etti ama PostgreSQL kaydı kaldı → tutarsız durum!
  @Transactional(rollbackFor = Exception.class) ile yönet.

KURAL 5 — application-secret.properties GİT'E GİRMEZ
  .gitignore'a ekle!
```

---

## 3. Maven Bağımlılıkları

```xml
<!-- pom.xml -->
<dependency>
    <groupId>org.web3j</groupId>
    <artifactId>core</artifactId>
    <version>4.11.3</version>
</dependency>
```

Web3j başka bir şey gerektirmiyor. ABI wrapper üretimi için CLI aracı kullanılacak (Bkz. Bölüm 8).

---

## 4. Konfigürasyon

### `application.properties` (git'e girer)

```properties
# Blockchain ağ
blockchain.network.http-url=http://localhost:8545
blockchain.network.chain-id=31337

# Kontrat — deploy sonrası JSON'dan okunur; asla hard-code etme
blockchain.contract.abi-path=classpath:contracts/MedicalRecordRegistry.json

# Gas
blockchain.gas.limit=300000
```

### `application-secret.properties` (git'e GİRMEZ — .gitignore'a ekle)

```properties
# Sistem cüzdanı private key
blockchain.wallet.private-key=0x...

# patientId salt — bir kez set edilir, asla değiştirilmez
blockchain.patient-id.salt=en-az-32-karakter-rastgele-bir-string-yaz-buraya
```

### `application-dev.properties`

```properties
# Geliştirme: Hardhat'ın hazır test hesabını kullan
blockchain.wallet.private-key=0xac0974bec39a17e36ba4a6b4d238ff944bacb478cbed5efcae784d7bf4f2ff80
# ↑ Herkese açık Hardhat test key — production'da kesinlikle kullanma!

blockchain.patient-id.salt=dev-salt-only
```

---

## 5. Sistem Cüzdanı Kurulumu

Deployment için bir Ethereum cüzdanına ihtiyacın var.

### Yeni Cüzdan Oluşturma (Bir Kez Çalıştır)

```java
// WalletSetup.java — sadece setup için
public static void main(String[] args) throws Exception {
    ECKeyPair keyPair   = Keys.createEcKeyPair();
    String privateKey   = keyPair.getPrivateKey().toString(16);
    String address      = "0x" + Keys.getAddress(keyPair);

    System.out.println("Private Key: " + privateKey);
    System.out.println("Address:     " + address);
    // Private Key → application-secret.properties'e yaz
    // Address     → Member 2'ye ver (deploy.js'e systemAdmin olarak girilecek)
    // Sepolia için: https://sepoliafaucet.com adresinden bu adrese test ETH al
}
```

Bu adresi Member 2'ye ilet; deploy scriptinde `systemAdmin` olarak kullanılacak ve `SYSTEM_ADMIN_ROLE` atanacak.

---

## 6. Hash Üretimi

### 6.1 PatientId (keccak256 + Salt)

```java
// service/PatientIdService.java
@Service
public class PatientIdService {

    @Value("${blockchain.patient-id.salt}")
    private String salt;

    /**
     * PostgreSQL UUID'sini blockchain'e gidecek patientId'ye dönüştürür.
     * Deterministik: aynı UUID + salt → her zaman aynı bytes32.
     * Salt asla değiştirilmemeli; değişirse tüm patientId'ler geçersizleşir.
     */
    public byte[] generate(UUID patientUUID) {
        String input = patientUUID.toString() + salt;
        return Hash.sha3(input.getBytes(StandardCharsets.UTF_8));
    }
}
```

### 6.2 RecordHash (SHA-256)

```java
// service/RecordHashService.java
@Service
public class RecordHashService {

    /**
     * Dosyanın SHA-256 hash'ini üretir.
     * Her zaman RAW byte[] üzerinden çalışır; base64 veya string üzerinden değil.
     * Hash tutarsızlığının %90'ı dosyanın encode/decode aşamasında bozulmasından kaynaklanır.
     */
    public byte[] compute(MultipartFile file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream is = file.getInputStream()) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            return digest.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public byte[] compute(byte[] fileBytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(fileBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
```

### 6.3 RecordType Sabitleri

```java
// constant/RecordType.java
public enum RecordType {
    LAB, PRESCRIPTION, IMAGING, PATHOLOGY, SURGERY, CONSULTATION;

    /** Kontratın beklediği bytes32 formatı */
    public byte[] toBytes32() {
        return Hash.sha3(name().getBytes(StandardCharsets.UTF_8));
    }
}
```

---

## 7. Web3j Konfigürasyon Bean'leri

```java
// config/BlockchainConfig.java
@Configuration
public class BlockchainConfig {

    @Value("${blockchain.network.http-url}")
    private String rpcUrl;

    @Value("${blockchain.wallet.private-key}")
    private String privateKey;

    @Value("${blockchain.gas.limit}")
    private long gasLimit;

    @Bean
    public Web3j web3j() {
        return Web3j.build(new HttpService(rpcUrl));
    }

    @Bean
    public Credentials credentials() {
        return Credentials.create(privateKey);
    }

    @Bean
    public ContractGasProvider gasProvider() {
        return new StaticGasProvider(
            DefaultGasProvider.GAS_PRICE,
            BigInteger.valueOf(gasLimit)
        );
    }
}
```

---

## 8. Kontrat Wrapper Üretimi

Web3j, ABI'den type-safe Java sınıfı otomatik üretir. Her deploy sonrası JSON güncellenir; bunu çalıştır.

```bash
# Web3j CLI kurulumu (bir kez)
curl -L get.web3j.io | sh && source ~/.web3j/source.sh

# Wrapper üretimi — backend klasöründe çalıştır
web3j generate hardhat \
  -a src/main/resources/contracts/MedicalRecordRegistry.json \
  -o src/main/java \
  -p com.project.blockchain.contract
```

Bu komut `MedicalRecordRegistry.java` dosyasını üretir. Tüm kontrat fonksiyonları bu sınıf üzerinden çağrılır.

### Kontrat Instance Yükleme

```java
// service/ContractLoaderService.java
@Service
public class ContractLoaderService {

    private final Web3j              web3j;
    private final Credentials        credentials;
    private final ContractGasProvider gasProvider;
    private MedicalRecordRegistry     contract;

    // JSON'dan contractAddress oku — hard-code etme!
    @Value("${blockchain.contract.address:}")
    private String contractAddress;

    @PostConstruct
    public void init() throws Exception {
        // Adres boşsa JSON'dan oku
        if (contractAddress == null || contractAddress.isBlank()) {
            contractAddress = loadAddressFromJson();
        }

        contract = MedicalRecordRegistry.load(contractAddress, web3j, credentials, gasProvider);

        if (!contract.isValid()) {
            throw new IllegalStateException(
                "Contract not found at: " + contractAddress +
                " — Blockchain klasöründe deploy.js çalıştırıldı mı?"
            );
        }
    }

    private String loadAddressFromJson() throws IOException {
        ClassPathResource resource = new ClassPathResource("contracts/MedicalRecordRegistry.json");
        ObjectMapper mapper = new ObjectMapper();
        JsonNode root = mapper.readTree(resource.getInputStream());
        return root.get("contractAddress").asText();
    }

    public MedicalRecordRegistry getContract() { return contract; }
}
```

---

## 9. Kontrat Fonksiyonlarını Çağırma

### 9.1 Doktor ve Hasta Kaydı

```java
// Yeni doktor sisteme eklendi → zincire de kayıt et
public void registerDoctor(String doctorWalletAddress) {
    try {
        TransactionReceipt receipt = contract.registerDoctor(doctorWalletAddress).send();
        log.info("Doctor registered. TX: {}", receipt.getTransactionHash());
    } catch (Exception e) {
        throw new BlockchainException("registerDoctor failed", e);
    }
}

// Yeni hasta sisteme eklendi → zincire de kayıt et
public void registerPatient(UUID patientUUID, String patientWalletAddress) {
    byte[] patientId = patientIdService.generate(patientUUID);
    try {
        TransactionReceipt receipt = contract.registerPatient(patientId, patientWalletAddress).send();
        log.info("Patient registered. TX: {}", receipt.getTransactionHash());
    } catch (Exception e) {
        throw new BlockchainException("registerPatient failed", e);
    }
}
```

### 9.2 Tıbbi Kayıt Ekleme

```java
@Transactional(rollbackFor = Exception.class)
public AddRecordResult addMedicalRecord(
        UUID          patientUUID,
        String        doctorWalletAddress,  // JWT'den gelir, inputtan değil!
        MultipartFile file,
        RecordType    recordType
) throws IOException {

    // 1. Hash'leri üret
    byte[] patientId  = patientIdService.generate(patientUUID);
    byte[] recordHash = recordHashService.compute(file);
    byte[] recType    = recordType.toBytes32();

    // 2. PostgreSQL'e PENDING durumunda yaz (dosya zaten kaydedildi varsayılıyor)
    MedicalRecord dbRecord = recordRepository.findByFileId(...)
        .orElseThrow();
    dbRecord.setRecordHashHex(Numeric.toHexString(recordHash));
    dbRecord.setBlockchainStatus("PENDING");
    recordRepository.save(dbRecord);

    // 3. Blockchain'e yaz
    // actualDoctorAddress = doctorWalletAddress (JWT'den doğrulanmış)
    TransactionReceipt receipt;
    try {
        receipt = contract
            .addRecord(patientId, recordHash, recType, doctorWalletAddress)
            .send();
    } catch (Exception e) {
        // @Transactional → PostgreSQL değişiklikleri de rollback edilir
        throw new BlockchainException("addRecord failed: " + e.getMessage(), e);
    }

    // 4. TX hash ile güncelle
    dbRecord.setTransactionHash(receipt.getTransactionHash());
    dbRecord.setBlockchainStatus("CONFIRMED");
    recordRepository.save(dbRecord);

    log.info("Record on-chain. TX: {}, Hash: {}",
        receipt.getTransactionHash(), Numeric.toHexString(recordHash));

    return new AddRecordResult(receipt.getTransactionHash(), Numeric.toHexString(recordHash));
}
```

### 9.3 Versiyonlanmış Kayıt Güncelleme

```java
@Transactional(rollbackFor = Exception.class)
public void addRecordVersion(
        UUID          patientUUID,
        String        doctorWalletAddress,
        MultipartFile newFile,
        RecordType    recordType,
        String        previousHashHex    // Eski kaydın hash'i — DB'den gelir
) throws IOException {

    byte[] patientId     = patientIdService.generate(patientUUID);
    byte[] newHash       = recordHashService.compute(newFile);
    byte[] prevHash      = Numeric.hexStringToByteArray(previousHashHex);
    byte[] recType       = recordType.toBytes32();

    try {
        TransactionReceipt receipt = contract
            .addRecordVersion(patientId, newHash, recType, prevHash, doctorWalletAddress)
            .send();

        log.info("Record version on-chain. TX: {}", receipt.getTransactionHash());
    } catch (Exception e) {
        throw new BlockchainException("addRecordVersion failed", e);
    }
}
```

### 9.4 Erişim Yönetimi

```java
public void grantAccess(UUID patientUUID, String doctorWalletAddress) {
    byte[] patientId = patientIdService.generate(patientUUID);
    try {
        TransactionReceipt receipt = contract.grantAccess(patientId, doctorWalletAddress).send();
        log.info("Access granted. TX: {}", receipt.getTransactionHash());
    } catch (Exception e) {
        throw new BlockchainException("grantAccess failed", e);
    }
}

public void revokeAccess(UUID patientUUID, String doctorWalletAddress) {
    byte[] patientId = patientIdService.generate(patientUUID);
    try {
        TransactionReceipt receipt = contract.revokeAccess(patientId, doctorWalletAddress).send();
        log.info("Access revoked. TX: {}", receipt.getTransactionHash());
    } catch (Exception e) {
        throw new BlockchainException("revokeAccess failed", e);
    }
}
```

### 9.5 Kayıt Doğrulama (View — Gas Yok)

```java
public VerificationResult verifyRecord(UUID patientUUID, byte[] fileBytes) {
    byte[] patientId  = patientIdService.generate(patientUUID);
    byte[] recordHash = recordHashService.compute(fileBytes);

    try {
        // verifyRecord bir view fonksiyon; TX göndermez, gas ödemez
        var result = contract.verifyRecord(patientId, recordHash).call();

        return VerificationResult.builder()
            .exists(result.component1())
            .isValid(result.component2())
            .timestamp(result.component3())
            .uploadedBy(result.component4())
            .recordHashHex(Numeric.toHexString(recordHash))
            .build();

    } catch (Exception e) {
        throw new BlockchainException("verifyRecord failed", e);
    }
}
```

---

## 10. Blockchain Servis Katmanı

```
service/
├── MedicalRecordService.java          ← HTTP ↔ iş mantığı orchestration
└── blockchain/
    ├── ContractLoaderService.java     ← Kontrat instance yönetimi
    ├── RecordBlockchainService.java   ← addRecord, addRecordVersion, invalidate
    ├── AccessBlockchainService.java   ← grantAccess, revokeAccess
    └── VerificationService.java       ← verifyRecord (read-only)

service/hash/
├── PatientIdService.java              ← keccak256(UUID + SALT)
└── RecordHashService.java             ← SHA-256(file)
```

`MedicalRecordService` hem DB hem blockchain ile konuşmamalıdır. Katman ayrımı:
- Test edilebilirlik → `RecordBlockchainService` mock'lanabilir
- Hata yönetimi → DB hatası ve blockchain hatası ayrı ele alınır

---

## 11. API Endpoint Tasarımı

```
POST   /api/v1/admin/doctors
       Body: { walletAddress }
       → registerDoctor() on-chain

POST   /api/v1/records
       Body: multipart/form-data (file, patientId, recordType)
       Auth: DOCTOR (JWT)
       → SHA-256 hash + addRecord() on-chain
       Response: { recordId, transactionHash, recordHashHex }

POST   /api/v1/records/{id}/version
       Body: multipart/form-data (newFile)
       Auth: DOCTOR (JWT)
       → addRecordVersion() on-chain

POST   /api/v1/records/{id}/invalidate
       Auth: DOCTOR (JWT)
       → invalidateRecord() on-chain

POST   /api/v1/access/grant
       Body: { patientId, doctorWalletAddress }
       Auth: PATIENT (JWT)
       → grantAccess() on-chain

DELETE /api/v1/access/revoke
       Body: { patientId, doctorWalletAddress }
       Auth: PATIENT (JWT)
       → revokeAccess() on-chain

GET    /api/v1/records/{id}/verify
       → verifyRecord() on-chain (view, gas yok)
       Response: { exists, isValid, timestamp, uploadedBy }
```

---

## 12. PostgreSQL Şema Önerileri

Mevcut tablolarına sadece birkaç kolon ekliyorsun. Ayrı bir audit tablosuna gerek yok; `transaction_hash` ve `blockchain_status` yeterli.

```sql
-- medical_records tablosuna ek kolonlar
ALTER TABLE medical_records
  ADD COLUMN IF NOT EXISTS record_hash_hex    VARCHAR(66),   -- "0x" + 64 hex
  ADD COLUMN IF NOT EXISTS transaction_hash   VARCHAR(66),   -- Blockchain TX hash
  ADD COLUMN IF NOT EXISTS blockchain_status  VARCHAR(20)    -- PENDING | CONFIRMED | FAILED
      DEFAULT 'PENDING',
  ADD COLUMN IF NOT EXISTS previous_record_id BIGINT         -- Versioning için FK (nullable)
      REFERENCES medical_records(id);

-- İndeks: TX hash ile hızlı arama
CREATE INDEX IF NOT EXISTS idx_medical_records_tx_hash
  ON medical_records(transaction_hash);

-- İndeks: Hash ile doğrulama sorguları
CREATE INDEX IF NOT EXISTS idx_medical_records_record_hash
  ON medical_records(record_hash_hex);
```

### blockchain_status Akışı

```
Dosya yüklendi      → PENDING
addRecord() TX onaylandı → CONFIRMED
addRecord() revert yedi  → FAILED   (rollback ile DB de temizlenir)
```

---

## 13. Yerel Geliştirme Ortamı

### Adım 1: Hardhat Node'u Başlat

```bash
# blockchain/ klasöründe
cd blockchain
npx hardhat node

# Çıktıda 20 test hesabı ve private key görürsün:
# Account #0: 0xf39Fd6e... (10000 ETH)
# Private Key: 0xac0974...
# ← Bu key'i application-dev.properties'e yaz
```

### Adım 2: Kontratı Deploy Et

```bash
# Başka terminalde, blockchain/ klasöründe
npx hardhat run scripts/deploy.js --network localhost

# Çıktı:
# Deployed to: 0x5FbDB2...
# ✅ ABI exported to backend and frontend
#
# Bu adres JSON dosyasına yazılır; Spring Boot onu oradan okur.
```

### Adım 3: Spring Boot'u Başlat

```bash
# backend/ klasöründe
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Hardhat node yeniden başlatıldığında kontrat adresi değişir; `deploy.js`'i tekrar çalıştır.

### Entegrasyon Testi

```java
@SpringBootTest
@ActiveProfiles("dev")
class BlockchainIntegrationTest {

    @Autowired RecordBlockchainService recordService;
    @Autowired ContractLoaderService   contractLoader;

    @Test
    void addRecord_happyPath() throws IOException {
        UUID   patientUUID = UUID.randomUUID();
        String doctorAddr  = "0x70997970C51812dc3A010C7d01b50e0d17dc79C8"; // Hardhat #1

        // Önce doktor ve hasta zincire kayıtlı olmalı
        // (setup'ta yapılmış varsayıyoruz)

        MockMultipartFile file = new MockMultipartFile(
            "file", "test.pdf", "application/pdf", "test content".getBytes()
        );

        var result = recordService.addMedicalRecord(patientUUID, doctorAddr, file, RecordType.LAB);

        assertThat(result.transactionHash()).isNotBlank();
        assertThat(result.transactionHash()).startsWith("0x");
    }

    @Test
    void verifyRecord_afterAdding_shouldReturnExists() throws IOException {
        // kayıt ekle → hash üret → verifyRecord → exists=true bekliyoruz
    }
}
```

---

## 14. Sık Yapılan Hatalar

```
HATA: "Contract not found at address"
  Sebep: Hardhat node yeniden başlatıldı, kontrat adresi değişti.
  Çözüm: blockchain/ klasöründe deploy.js'i tekrar çalıştır.

HATA: "Not a registered doctor" (revert)
  Sebep: Kullanıcı DB'ye eklendi ama registerDoctor() blockchain'de çağrılmadı.
  Çözüm: Kullanıcı oluşturma servisinde registerDoctor() çağrısını unutma.

HATA: SHA-256 hash uyuşmuyor — verifyRecord false dönüyor
  Sebep: Dosya upload → hash aşamasında base64 encode/decode veya
         content-type dönüşümü ile bozulmuş.
  Çözüm: Hash'i her zaman RAW byte[] üzerinden üret.
         MultipartFile.getInputStream()'den direkt oku.

HATA: @Transactional rollback çalışmıyor
  Sebep: Varsayılan @Transactional sadece unchecked exception'da rollback yapar.
  Çözüm: @Transactional(rollbackFor = Exception.class) kullan.

HATA: "execution reverted" — detay yok
  Sebep: Web3j bazı revert mesajlarını düzgün parse edemez.
  Çözüm: Hardhat konsol çıktısını kontrol et; revert sebebi orada yazar.
         İlk aşamada Hardhat node çalışıyorken test et.

HATA: "Invalid private key"
  Sebep: Private key'in başında "0x" eksik.
  Çözüm: application-secret.properties'te "0x" ile başladığından emin ol.
```

---

*Sorular için Member 2'nin blockchain PR'larına yorum bırak.*
