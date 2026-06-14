const { ethers } = require("hardhat");

/**
 * Kontratı test ortamına deploy eder.
 * @returns {{ registry, systemAdmin, doctor, patient, stranger, signers }}
 */
async function deployContract() {
  const signers = await ethers.getSigners();
  const [systemAdmin, doctor, patient, stranger] = signers;

  const Registry = await ethers.getContractFactory("MedicalRecordRegistry");
  const registry = await Registry.deploy(systemAdmin.address);
  await registry.waitForDeployment();

  return { registry, systemAdmin, doctor, patient, stranger, signers };
}

/**
 * Bir adresi DOCTOR_ROLE ile sisteme kaydeder.
 */
async function registerDoctorHelper(registry, systemAdmin, doctorAddress) {
  return registry.connect(systemAdmin).registerDoctor(doctorAddress);
}

/**
 * Bir hastayı sisteme kaydeder.
 */
async function registerPatientHelper(registry, systemAdmin, patientId, patientAddress) {
  return registry.connect(systemAdmin).registerPatient(patientId, patientAddress);
}

/**
 * Bir doktora belirli bir hasta için erişim izni verir.
 */
async function grantAccessHelper(registry, systemAdmin, patientId, doctorAddress) {
  return registry.connect(systemAdmin).grantAccess(patientId, doctorAddress);
}

/** ethers.id() kısayolu — patientId üretimi */
function makePatientId(str) {
  return ethers.id(str);
}

/** ethers.id() kısayolu — recordHash üretimi */
function makeRecordHash(str) {
  return ethers.id(str);
}

/** ethers.id() kısayolu — recordType üretimi */
function makeRecordType(str) {
  return ethers.id(str);
}

module.exports = {
  deployContract,
  registerDoctorHelper,
  registerPatientHelper,
  grantAccessHelper,
  makePatientId,
  makeRecordHash,
  makeRecordType,
};
