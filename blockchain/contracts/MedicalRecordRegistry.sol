// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

import "@openzeppelin/contracts/access/AccessControl.sol";
import "@openzeppelin/contracts/utils/Pausable.sol";
import "@openzeppelin/contracts/utils/ReentrancyGuard.sol";

contract MedicalRecordRegistry is AccessControl, Pausable, ReentrancyGuard {

    // ─── Rol Sabitleri ───────────────────────────────────────────────────────
    bytes32 public constant SYSTEM_ADMIN_ROLE = keccak256("SYSTEM_ADMIN_ROLE");
    bytes32 public constant DOCTOR_ROLE       = keccak256("DOCTOR_ROLE");
    bytes32 public constant PATIENT_ROLE      = keccak256("PATIENT_ROLE");

    // ─── Veri Yapıları ────────────────────────────────────────────────────────
    struct MedicalRecord {
        bytes32 recordHash;    // SHA-256(dosya_byte_içeriği)
        address uploadedBy;    // Gerçek doktorun adresi (actualDoctorAddress)
        uint256 timestamp;     // block.timestamp
        bool    isValid;       // false = soft-delete; audit trail korunur
        bytes32 recordType;    // keccak256("LAB") | keccak256("PRESCRIPTION") vb.
        bytes32 previousHash;  // bytes32(0) = yeni kayıt | eski hash = güncelleme
    }

    // ─── Storage ──────────────────────────────────────────────────────────────
    mapping(bytes32 => MedicalRecord[])              private patientRecords;
    mapping(bytes32 => mapping(address => bool))     private accessPermissions;
    mapping(bytes32 => bool)                         private recordHashExists;
    mapping(bytes32 => uint256)                      public  recordCount;
    mapping(bytes32 => address)                      private patientAddresses;

    // ─── Events ───────────────────────────────────────────────────────────────
    event RecordAdded(
        bytes32 indexed patientId,
        bytes32 indexed recordHash,
        address indexed uploadedBy,
        uint256         timestamp,
        bytes32         recordType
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
    event DoctorRemoved(address indexed doctorAddress, uint256 timestamp);
    event PatientRegistered(bytes32 indexed patientId, address indexed patientAddress);

    // ─── Constructor ──────────────────────────────────────────────────────────
    constructor(address systemAdmin) {
        _grantRole(DEFAULT_ADMIN_ROLE, systemAdmin);
        _grantRole(SYSTEM_ADMIN_ROLE,  systemAdmin);

        // SYSTEM_ADMIN_ROLE hangi rolleri yönetebilir
        _setRoleAdmin(DOCTOR_ROLE,  SYSTEM_ADMIN_ROLE);
        _setRoleAdmin(PATIENT_ROLE, SYSTEM_ADMIN_ROLE);
    }

    // ─── Admin Fonksiyonları ──────────────────────────────────────────────────

    function registerDoctor(address doctorAddress)
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(doctorAddress != address(0), "Invalid doctor address");
        require(!hasRole(DOCTOR_ROLE, doctorAddress), "Already a doctor");
        _grantRole(DOCTOR_ROLE, doctorAddress);
        emit DoctorRegistered(doctorAddress, block.timestamp);
    }

    function removeDoctor(address doctorAddress)
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(hasRole(DOCTOR_ROLE, doctorAddress), "Not a registered doctor");
        _revokeRole(DOCTOR_ROLE, doctorAddress);
        emit DoctorRemoved(doctorAddress, block.timestamp);
    }

    function registerPatient(bytes32 patientId, address patientAddress)
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(patientAddress != address(0), "Invalid patient address");
        require(patientAddresses[patientId] == address(0), "Patient already registered");
        patientAddresses[patientId] = patientAddress;
        _grantRole(PATIENT_ROLE, patientAddress);
        emit PatientRegistered(patientId, patientAddress);
    }

    function pause()   external onlyRole(SYSTEM_ADMIN_ROLE) { _pause(); }
    function unpause() external onlyRole(SYSTEM_ADMIN_ROLE) { _unpause(); }

    // ─── Kayıt Fonksiyonları ─────────────────────────────────────────────────

    /**
     * Backend Relayer Pattern:
     * msg.sender = sistem cüzdanı (SYSTEM_ADMIN_ROLE)
     * actualDoctorAddress = JWT'den doğrulanmış doktorun Ethereum adresi
     * uploadedBy = actualDoctorAddress (sistem cüzdanı değil)
     */
    function addRecord(
        bytes32 patientId,
        bytes32 recordHash,
        bytes32 recordType,
        address actualDoctorAddress
    )
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
        nonReentrant
    {
        require(hasRole(DOCTOR_ROLE, actualDoctorAddress), "Not a registered doctor");
        require(patientAddresses[patientId] != address(0), "Patient not registered");
        require(accessPermissions[patientId][actualDoctorAddress], "Doctor has no access");
        require(!recordHashExists[recordHash], "Duplicate record hash");

        patientRecords[patientId].push(MedicalRecord({
            recordHash:   recordHash,
            uploadedBy:   actualDoctorAddress,
            timestamp:    block.timestamp,
            isValid:      true,
            recordType:   recordType,
            previousHash: bytes32(0)
        }));

        recordHashExists[recordHash] = true;
        recordCount[patientId]++;

        emit RecordAdded(patientId, recordHash, actualDoctorAddress, block.timestamp, recordType);
    }

    function addRecordVersion(
        bytes32 patientId,
        bytes32 newRecordHash,
        bytes32 recordType,
        bytes32 previousRecordHash,
        address actualDoctorAddress
    )
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
        nonReentrant
    {
        require(hasRole(DOCTOR_ROLE, actualDoctorAddress), "Not a registered doctor");
        require(patientAddresses[patientId] != address(0), "Patient not registered");
        require(accessPermissions[patientId][actualDoctorAddress], "Doctor has no access");
        require(!recordHashExists[newRecordHash], "Duplicate record hash");
        require(recordHashExists[previousRecordHash], "Previous hash not found");

        patientRecords[patientId].push(MedicalRecord({
            recordHash:   newRecordHash,
            uploadedBy:   actualDoctorAddress,
            timestamp:    block.timestamp,
            isValid:      true,
            recordType:   recordType,
            previousHash: previousRecordHash
        }));

        recordHashExists[newRecordHash] = true;
        recordCount[patientId]++;

        emit RecordVersionAdded(patientId, newRecordHash, previousRecordHash, actualDoctorAddress, block.timestamp);
    }

    function invalidateRecord(
        bytes32 patientId,
        uint256 recordIndex,
        address actualDoctorAddress
    )
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(patientAddresses[patientId] != address(0), "Patient not registered");
        require(recordIndex < patientRecords[patientId].length, "Record index out of bounds");

        MedicalRecord storage record = patientRecords[patientId][recordIndex];
        require(record.isValid, "Record already invalidated");
        require(record.uploadedBy == actualDoctorAddress, "Only uploader can invalidate");

        record.isValid = false;

        emit RecordInvalidated(patientId, recordIndex, actualDoctorAddress);
    }

    // ─── Erişim Fonksiyonları ─────────────────────────────────────────────────

    function grantAccess(bytes32 patientId, address doctorAddress)
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(patientAddresses[patientId] != address(0), "Patient not registered");
        require(hasRole(DOCTOR_ROLE, doctorAddress), "Not a registered doctor");
        require(!accessPermissions[patientId][doctorAddress], "Access already granted");

        accessPermissions[patientId][doctorAddress] = true;

        emit AccessGranted(patientId, doctorAddress, block.timestamp);
    }

    function revokeAccess(bytes32 patientId, address doctorAddress)
        external
        onlyRole(SYSTEM_ADMIN_ROLE)
        whenNotPaused
    {
        require(accessPermissions[patientId][doctorAddress], "No access to revoke");

        accessPermissions[patientId][doctorAddress] = false;

        emit AccessRevoked(patientId, doctorAddress, block.timestamp);
    }

    // ─── View Fonksiyonları ───────────────────────────────────────────────────

    function getRecord(bytes32 patientId, uint256 index)
        external
        view
        returns (MedicalRecord memory)
    {
        require(index < patientRecords[patientId].length, "Record index out of bounds");
        return patientRecords[patientId][index];
    }

    function getRecordCount(bytes32 patientId)
        external
        view
        returns (uint256)
    {
        return recordCount[patientId];
    }

    function verifyRecord(bytes32 patientId, bytes32 recordHash)
        external
        view
        returns (bool exists, bool isValid, uint256 timestamp, address uploadedBy)
    {
        if (!recordHashExists[recordHash]) {
            return (false, false, 0, address(0));
        }

        MedicalRecord[] storage records = patientRecords[patientId];
        for (uint256 i = 0; i < records.length; i++) {
            if (records[i].recordHash == recordHash) {
                return (
                    true,
                    records[i].isValid,
                    records[i].timestamp,
                    records[i].uploadedBy
                );
            }
        }

        return (false, false, 0, address(0));
    }

    function hasAccess(bytes32 patientId, address doctor)
        external
        view
        returns (bool)
    {
        return accessPermissions[patientId][doctor];
    }

    function isDoctor(address account)
        external
        view
        returns (bool)
    {
        return hasRole(DOCTOR_ROLE, account);
    }

    function isPatient(address account)
        external
        view
        returns (bool)
    {
        return hasRole(PATIENT_ROLE, account);
    }
}
