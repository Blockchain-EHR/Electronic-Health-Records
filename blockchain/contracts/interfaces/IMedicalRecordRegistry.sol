// SPDX-License-Identifier: MIT
pragma solidity ^0.8.20;

interface IMedicalRecordRegistry {

    // ─── Struct ───────────────────────────────────────────────────────────────
    struct MedicalRecord {
        bytes32 recordHash;
        address uploadedBy;
        uint256 timestamp;
        bool    isValid;
        bytes32 recordType;
        bytes32 previousHash;
    }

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

    // ─── Admin Fonksiyonları ──────────────────────────────────────────────────
    function registerDoctor(address doctorAddress) external;
    function removeDoctor(address doctorAddress) external;
    function registerPatient(bytes32 patientId, address patientAddress) external;
    function pause() external;
    function unpause() external;

    // ─── Kayıt Fonksiyonları ─────────────────────────────────────────────────
    function addRecord(
        bytes32 patientId,
        bytes32 recordHash,
        bytes32 recordType,
        address actualDoctorAddress
    ) external;

    function addRecordVersion(
        bytes32 patientId,
        bytes32 newRecordHash,
        bytes32 recordType,
        bytes32 previousRecordHash,
        address actualDoctorAddress
    ) external;

    function invalidateRecord(
        bytes32 patientId,
        uint256 recordIndex,
        address actualDoctorAddress
    ) external;

    // ─── Erişim Fonksiyonları ─────────────────────────────────────────────────
    function grantAccess(bytes32 patientId, address doctorAddress) external;
    function revokeAccess(bytes32 patientId, address doctorAddress) external;

    // ─── View Fonksiyonları ───────────────────────────────────────────────────
    function getRecord(bytes32 patientId, uint256 index)
        external view returns (MedicalRecord memory);

    function getRecordCount(bytes32 patientId)
        external view returns (uint256);

    function verifyRecord(bytes32 patientId, bytes32 recordHash)
        external view returns (bool exists, bool isValid, uint256 timestamp, address uploadedBy);

    function hasAccess(bytes32 patientId, address doctor)
        external view returns (bool);

    function isDoctor(address account) external view returns (bool);
    function isPatient(address account) external view returns (bool);
}
