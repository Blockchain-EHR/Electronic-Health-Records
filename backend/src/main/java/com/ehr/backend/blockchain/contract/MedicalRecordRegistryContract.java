package com.ehr.backend.blockchain.contract;

import org.web3j.abi.TypeReference;
import org.web3j.abi.datatypes.Address;
import org.web3j.abi.datatypes.Bool;
import org.web3j.abi.datatypes.Function;
import org.web3j.abi.datatypes.Type;
import org.web3j.abi.datatypes.generated.Bytes32;
import org.web3j.abi.datatypes.generated.Uint256;
import org.web3j.protocol.Web3j;
import org.web3j.protocol.core.RemoteFunctionCall;
import org.web3j.protocol.core.methods.response.TransactionReceipt;
import org.web3j.tx.Contract;
import org.web3j.tx.TransactionManager;
import org.web3j.tx.gas.ContractGasProvider;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class MedicalRecordRegistryContract extends Contract {

    public static final String BINARY =
            Contract.BIN_NOT_PROVIDED;

    public static final String FUNC_REGISTER_DOCTOR =
            "registerDoctor";

    public static final String FUNC_REGISTER_PATIENT =
            "registerPatient";

    public static final String FUNC_GRANT_ACCESS =
            "grantAccess";

    public static final String FUNC_ADD_RECORD =
            "addRecord";

    public static final String FUNC_GET_RECORD_COUNT =
            "getRecordCount";

    public static final String FUNC_VERIFY_RECORD =
            "verifyRecord";

    public static final String FUNC_IS_DOCTOR =
            "isDoctor";

    public static final String FUNC_IS_PATIENT =
            "isPatient";

    public static final String FUNC_HAS_ACCESS =
            "hasAccess";

    protected MedicalRecordRegistryContract(
            String contractAddress,
            Web3j web3j,
            TransactionManager transactionManager,
            ContractGasProvider gasProvider
    ) {
        super(
                BINARY,
                contractAddress,
                web3j,
                transactionManager,
                gasProvider
        );
    }

    public static MedicalRecordRegistryContract load(
            String contractAddress,
            Web3j web3j,
            TransactionManager transactionManager,
            ContractGasProvider gasProvider
    ) {
        return new MedicalRecordRegistryContract(
                contractAddress,
                web3j,
                transactionManager,
                gasProvider
        );
    }

    public RemoteFunctionCall<TransactionReceipt>
    registerDoctor(
            String doctorAddress
    ) {
        Function function = new Function(
                FUNC_REGISTER_DOCTOR,
                Collections.<Type>singletonList(
                        new Address(doctorAddress)
                ),
                Collections.emptyList()
        );

        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt>
    registerPatient(
            byte[] patientId,
            String patientAddress
    ) {
        Function function = new Function(
                FUNC_REGISTER_PATIENT,
                Arrays.<Type>asList(
                        new Bytes32(patientId),
                        new Address(patientAddress)
                ),
                Collections.emptyList()
        );

        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt>
    grantAccess(
            byte[] patientId,
            String doctorAddress
    ) {
        Function function = new Function(
                FUNC_GRANT_ACCESS,
                Arrays.<Type>asList(
                        new Bytes32(patientId),
                        new Address(doctorAddress)
                ),
                Collections.emptyList()
        );

        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<TransactionReceipt>
    addRecord(
            byte[] patientId,
            byte[] recordHash,
            byte[] recordType,
            String actualDoctorAddress
    ) {
        Function function = new Function(
                FUNC_ADD_RECORD,
                Arrays.<Type>asList(
                        new Bytes32(patientId),
                        new Bytes32(recordHash),
                        new Bytes32(recordType),
                        new Address(actualDoctorAddress)
                ),
                Collections.emptyList()
        );

        return executeRemoteCallTransaction(function);
    }

    public RemoteFunctionCall<BigInteger> getRecordCount(
            byte[] patientId
    ) {
        Function function = new Function(
                FUNC_GET_RECORD_COUNT,
                Collections.<Type>singletonList(
                        new Bytes32(patientId)
                ),
                Collections.<TypeReference<?>>singletonList(
                        new TypeReference<Uint256>() {
                        }
                )
        );

        return executeRemoteCallSingleValueReturn(
                function,
                BigInteger.class
        );
    }

    public RemoteFunctionCall<RecordVerification>
    verifyRecord(
            byte[] patientId,
            byte[] recordHash
    ) {
        Function function = new Function(
                FUNC_VERIFY_RECORD,
                Arrays.<Type>asList(
                        new Bytes32(patientId),
                        new Bytes32(recordHash)
                ),
                Arrays.<TypeReference<?>>asList(
                        new TypeReference<Bool>() {
                        },
                        new TypeReference<Bool>() {
                        },
                        new TypeReference<Uint256>() {
                        },
                        new TypeReference<Address>() {
                        }
                )
        );

        return new RemoteFunctionCall<>(
                function,
                () -> {
                    List<Type> values =
                            executeCallMultipleValueReturn(
                                    function
                            );

                    if (values.size() != 4) {
                        throw new IllegalStateException(
                                "verifyRecord returned an "
                                        + "unexpected number of values"
                        );
                    }

                    return new RecordVerification(
                            (Boolean) values
                                    .get(0)
                                    .getValue(),
                            (Boolean) values
                                    .get(1)
                                    .getValue(),
                            (BigInteger) values
                                    .get(2)
                                    .getValue(),
                            values
                                    .get(3)
                                    .getValue()
                                    .toString()
                    );
                }
        );
    }

    public RemoteFunctionCall<Boolean> isDoctor(
            String accountAddress
    ) {
        Function function = new Function(
                FUNC_IS_DOCTOR,
                Collections.<Type>singletonList(
                        new Address(accountAddress)
                ),
                Collections.<TypeReference<?>>singletonList(
                        new TypeReference<Bool>() {
                        }
                )
        );

        return executeRemoteCallSingleValueReturn(
                function,
                Boolean.class
        );
    }

    public RemoteFunctionCall<Boolean> isPatient(
            String accountAddress
    ) {
        Function function = new Function(
                FUNC_IS_PATIENT,
                Collections.<Type>singletonList(
                        new Address(accountAddress)
                ),
                Collections.<TypeReference<?>>singletonList(
                        new TypeReference<Bool>() {
                        }
                )
        );

        return executeRemoteCallSingleValueReturn(
                function,
                Boolean.class
        );
    }

    public RemoteFunctionCall<Boolean> hasAccess(
            byte[] patientId,
            String doctorAddress
    ) {
        Function function = new Function(
                FUNC_HAS_ACCESS,
                Arrays.<Type>asList(
                        new Bytes32(patientId),
                        new Address(doctorAddress)
                ),
                Collections.<TypeReference<?>>singletonList(
                        new TypeReference<Bool>() {
                        }
                )
        );

        return executeRemoteCallSingleValueReturn(
                function,
                Boolean.class
        );
    }

    public record RecordVerification(
            boolean exists,
            boolean valid,
            BigInteger timestamp,
            String uploadedBy
    ) {
    }
}