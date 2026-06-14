const { expect } = require("chai");
const { anyValue } = require("@nomicfoundation/hardhat-chai-matchers/withArgs");
const {
  deployContract,
  registerDoctorHelper,
  registerPatientHelper,
  grantAccessHelper,
  makePatientId,
  makeRecordHash,
  makeRecordType,
} = require("./helpers/testUtils");

describe("MedicalRecordRegistry", function () {

  // ─── Shared fixtures ────────────────────────────────────────────────────
  let registry, systemAdmin, doctor, patient, stranger, signers;
  let patientId, recordHash, recordType;

  beforeEach(async function () {
    ({ registry, systemAdmin, doctor, patient, stranger, signers } =
      await deployContract());

    patientId  = makePatientId("patient-001");
    recordHash = makeRecordHash("sha256-file-hash-001");
    recordType = makeRecordType("LAB");
  });

  // ─── Deployment ─────────────────────────────────────────────────────────
  describe("Deployment", function () {

    it("systemAdmin SYSTEM_ADMIN_ROLE sahibi olmalı", async function () {
      const role = await registry.SYSTEM_ADMIN_ROLE();
      expect(await registry.hasRole(role, systemAdmin.address)).to.be.true;
    });

    it("systemAdmin DEFAULT_ADMIN_ROLE sahibi olmalı", async function () {
      const role = await registry.DEFAULT_ADMIN_ROLE();
      expect(await registry.hasRole(role, systemAdmin.address)).to.be.true;
    });

    it("Kontrat pause durumunda olmamalı", async function () {
      expect(await registry.paused()).to.be.false;
    });
  });

  // ─── RBAC ───────────────────────────────────────────────────────────────
  describe("RBAC", function () {

    it("SYSTEM_ADMIN doktoru kayıt edebilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).registerDoctor(doctor.address)
      )
        .to.emit(registry, "DoctorRegistered")
        .withArgs(doctor.address, anyValue);

      expect(await registry.isDoctor(doctor.address)).to.be.true;
    });

    it("SYSTEM_ADMIN hastayı kayıt edebilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).registerPatient(patientId, patient.address)
      )
        .to.emit(registry, "PatientRegistered")
        .withArgs(patientId, patient.address);
    });

    it("SYSTEM_ADMIN doktoru kaldırabilmeli", async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await expect(
        registry.connect(systemAdmin).removeDoctor(doctor.address)
      )
        .to.emit(registry, "DoctorRemoved")
        .withArgs(doctor.address, anyValue);

      expect(await registry.isDoctor(doctor.address)).to.be.false;
    });

    it("Yetkisiz adres doktor kayıt edemez", async function () {
      await expect(
        registry.connect(stranger).registerDoctor(doctor.address)
      ).to.be.reverted;
    });

    it("Yetkisiz adres hasta kayıt edemez", async function () {
      await expect(
        registry.connect(stranger).registerPatient(patientId, patient.address)
      ).to.be.reverted;
    });

    it("Kayıtsız doktoru kaldırmaya çalışmak revert etmeli", async function () {
      await expect(
        registry.connect(systemAdmin).removeDoctor(stranger.address)
      ).to.be.revertedWith("Not a registered doctor");
    });
  });

  // ─── addRecord() ────────────────────────────────────────────────────────
  describe("addRecord()", function () {

    beforeEach(async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);
    });

    it("SYSTEM_ADMIN yetkili doktor adına kayıt ekleyebilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      ).to.emit(registry, "RecordAdded");

      expect(await registry.getRecordCount(patientId)).to.equal(1);
    });

    it("uploadedBy = actualDoctorAddress olmalı, sistem cüzdanı değil", async function () {
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      )
        .to.emit(registry, "RecordAdded")
        .withArgs(patientId, recordHash, doctor.address, anyValue, recordType);

      const record = await registry.getRecord(patientId, 0);
      expect(record.uploadedBy).to.equal(doctor.address);
      expect(record.uploadedBy).to.not.equal(systemAdmin.address);
    });

    it("RecordAdded event doğru argümanlarla emit edilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      )
        .to.emit(registry, "RecordAdded")
        .withArgs(patientId, recordHash, doctor.address, anyValue, recordType);
    });

    it("Kayıtsız doktor adresi ile addRecord revert etmeli", async function () {
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, stranger.address
        )
      ).to.be.revertedWith("Not a registered doctor");
    });

    it("Erişim izni olmayan doktor için addRecord revert etmeli", async function () {
      const anotherDoctor = signers[4];
      await registerDoctorHelper(registry, systemAdmin, anotherDoctor.address);

      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, anotherDoctor.address
        )
      ).to.be.revertedWith("Doctor has no access");
    });

    it("Kayıtsız hasta için addRecord revert etmeli", async function () {
      const unknownPatientId = makePatientId("unknown-patient");
      await expect(
        registry.connect(systemAdmin).addRecord(
          unknownPatientId, recordHash, recordType, doctor.address
        )
      ).to.be.revertedWith("Patient not registered");
    });

    it("Duplicate hash addRecord revert etmeli", async function () {
      await registry.connect(systemAdmin).addRecord(
        patientId, recordHash, recordType, doctor.address
      );
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      ).to.be.revertedWith("Duplicate record hash");
    });

    it("Pause modunda addRecord revert etmeli", async function () {
      await registry.connect(systemAdmin).pause();
      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      ).to.be.reverted;
    });
  });

  // ─── addRecordVersion() ─────────────────────────────────────────────────
  describe("addRecordVersion()", function () {

    let hashV1, hashV2;

    beforeEach(async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);

      hashV1 = makeRecordHash("file-v1");
      hashV2 = makeRecordHash("file-v2");

      await registry.connect(systemAdmin).addRecord(
        patientId, hashV1, recordType, doctor.address
      );
    });

    it("Geçerli previousHash ile yeni versiyon eklenebilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).addRecordVersion(
          patientId, hashV2, recordType, hashV1, doctor.address
        )
      ).to.emit(registry, "RecordVersionAdded");

      expect(await registry.getRecordCount(patientId)).to.equal(2);
    });

    it("previousHash alanı kayıtta doğru set edilmeli", async function () {
      await registry.connect(systemAdmin).addRecordVersion(
        patientId, hashV2, recordType, hashV1, doctor.address
      );

      const v2 = await registry.getRecord(patientId, 1);
      expect(v2.previousHash).to.equal(hashV1);
    });

    it("Zincirde olmayan previousHash revert etmeli", async function () {
      const nonExistentHash = makeRecordHash("does-not-exist");
      await expect(
        registry.connect(systemAdmin).addRecordVersion(
          patientId, hashV2, recordType, nonExistentHash, doctor.address
        )
      ).to.be.revertedWith("Previous hash not found");
    });

    it("RecordVersionAdded event doğru argümanlarla emit edilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).addRecordVersion(
          patientId, hashV2, recordType, hashV1, doctor.address
        )
      )
        .to.emit(registry, "RecordVersionAdded")
        .withArgs(patientId, hashV2, hashV1, doctor.address, anyValue);
    });
  });

  // ─── grantAccess() / revokeAccess() ─────────────────────────────────────
  describe("grantAccess() / revokeAccess()", function () {

    beforeEach(async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
    });

    it("Erişim verilebilmeli ve AccessGranted emit edilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).grantAccess(patientId, doctor.address)
      )
        .to.emit(registry, "AccessGranted")
        .withArgs(patientId, doctor.address, anyValue);

      expect(await registry.hasAccess(patientId, doctor.address)).to.be.true;
    });

    it("Erişim geri alınabilmeli ve AccessRevoked emit edilmeli", async function () {
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);

      await expect(
        registry.connect(systemAdmin).revokeAccess(patientId, doctor.address)
      )
        .to.emit(registry, "AccessRevoked")
        .withArgs(patientId, doctor.address, anyValue);

      expect(await registry.hasAccess(patientId, doctor.address)).to.be.false;
    });

    it("Kayıtsız hasta için grantAccess revert etmeli", async function () {
      const unknownPatientId = makePatientId("unknown");
      await expect(
        registry.connect(systemAdmin).grantAccess(unknownPatientId, doctor.address)
      ).to.be.revertedWith("Patient not registered");
    });

    it("DOCTOR_ROLE olmayan adrese grantAccess revert etmeli", async function () {
      await expect(
        registry.connect(systemAdmin).grantAccess(patientId, stranger.address)
      ).to.be.revertedWith("Not a registered doctor");
    });

    it("Zaten verilmiş erişimi tekrar grantAccess revert etmeli", async function () {
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);
      await expect(
        registry.connect(systemAdmin).grantAccess(patientId, doctor.address)
      ).to.be.revertedWith("Access already granted");
    });
  });

  // ─── verifyRecord() ─────────────────────────────────────────────────────
  describe("verifyRecord()", function () {

    beforeEach(async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);
      await registry.connect(systemAdmin).addRecord(
        patientId, recordHash, recordType, doctor.address
      );
    });

    it("Yazılan hash: exists=true, isValid=true döndürmeli", async function () {
      const result = await registry.verifyRecord(patientId, recordHash);
      expect(result.exists).to.be.true;
      expect(result.isValid).to.be.true;
      expect(result.uploadedBy).to.equal(doctor.address);
      expect(result.timestamp).to.be.greaterThan(0);
    });

    it("Geçersiz kılınan kayıt: exists=true, isValid=false döndürmeli", async function () {
      await registry.connect(systemAdmin).invalidateRecord(
        patientId, 0, doctor.address
      );

      const result = await registry.verifyRecord(patientId, recordHash);
      expect(result.exists).to.be.true;
      expect(result.isValid).to.be.false;
    });

    it("Hiç yazılmamış hash: exists=false döndürmeli", async function () {
      const unknownHash = makeRecordHash("never-uploaded");
      const result = await registry.verifyRecord(patientId, unknownHash);
      expect(result.exists).to.be.false;
    });
  });

  // ─── invalidateRecord() ─────────────────────────────────────────────────
  describe("invalidateRecord()", function () {

    beforeEach(async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);
      await registry.connect(systemAdmin).addRecord(
        patientId, recordHash, recordType, doctor.address
      );
    });

    it("Kaydı yükleyen doktor invalidate edebilmeli", async function () {
      await expect(
        registry.connect(systemAdmin).invalidateRecord(patientId, 0, doctor.address)
      )
        .to.emit(registry, "RecordInvalidated")
        .withArgs(patientId, 0, doctor.address);

      const record = await registry.getRecord(patientId, 0);
      expect(record.isValid).to.be.false;
    });

    it("Kaydı yüklemeyen doktor invalidate edemez", async function () {
      const anotherDoctor = signers[4];
      await registerDoctorHelper(registry, systemAdmin, anotherDoctor.address);

      await expect(
        registry.connect(systemAdmin).invalidateRecord(patientId, 0, anotherDoctor.address)
      ).to.be.revertedWith("Only uploader can invalidate");
    });

    it("Zaten geçersiz kılınan kaydı tekrar invalidate etmek revert etmeli", async function () {
      await registry.connect(systemAdmin).invalidateRecord(patientId, 0, doctor.address);
      await expect(
        registry.connect(systemAdmin).invalidateRecord(patientId, 0, doctor.address)
      ).to.be.revertedWith("Record already invalidated");
    });
  });

  // ─── Pause ──────────────────────────────────────────────────────────────
  describe("Pause", function () {

    it("SYSTEM_ADMIN pause yapabilmeli", async function () {
      await registry.connect(systemAdmin).pause();
      expect(await registry.paused()).to.be.true;
    });

    it("SYSTEM_ADMIN unpause yapabilmeli", async function () {
      await registry.connect(systemAdmin).pause();
      await registry.connect(systemAdmin).unpause();
      expect(await registry.paused()).to.be.false;
    });

    it("Yetkisiz adres pause yapamaz", async function () {
      await expect(
        registry.connect(stranger).pause()
      ).to.be.reverted;
    });

    it("Pause'da addRecord revert etmeli", async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);
      await grantAccessHelper(registry, systemAdmin, patientId, doctor.address);

      await registry.connect(systemAdmin).pause();

      await expect(
        registry.connect(systemAdmin).addRecord(
          patientId, recordHash, recordType, doctor.address
        )
      ).to.be.reverted;
    });

    it("Pause'da grantAccess revert etmeli", async function () {
      await registerDoctorHelper(registry, systemAdmin, doctor.address);
      await registerPatientHelper(registry, systemAdmin, patientId, patient.address);

      await registry.connect(systemAdmin).pause();

      await expect(
        registry.connect(systemAdmin).grantAccess(patientId, doctor.address)
      ).to.be.reverted;
    });
  });
});
