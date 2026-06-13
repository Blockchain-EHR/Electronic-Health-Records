const { ethers, network } = require("hardhat");
const fs   = require("fs");
const path = require("path");

async function main() {
  const [deployer] = await ethers.getSigners();
  console.log("Deploying with:", deployer.address);
  console.log("Network:", network.name);

  const Registry = await ethers.getContractFactory("MedicalRecordRegistry");
  const registry = await Registry.deploy(deployer.address);
  await registry.waitForDeployment();

  const contractAddress = await registry.getAddress();
  console.log("Deployed to:", contractAddress);

  const artifactPath = path.join(
    __dirname,
    "../artifacts/contracts/MedicalRecordRegistry.sol/MedicalRecordRegistry.json"
  );
  const artifact = JSON.parse(fs.readFileSync(artifactPath, "utf8"));

  const exportData = {
    contractAddress,
    abi:        artifact.abi,
    network:    network.name,
    deployedAt: new Date().toISOString(),
  };

  const toBackend  = path.join(
    __dirname,
    "../../backend/src/main/resources/contracts"
  );
  const toFrontend = path.join(
    __dirname,
    "../../frontend/src/contracts"
  );

  [toBackend, toFrontend].forEach((dir) => {
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(
      path.join(dir, "MedicalRecordRegistry.json"),
      JSON.stringify(exportData, null, 2)
    );
    console.log("ABI exported to:", dir);
  });

  console.log("\nDeploy tamamlandi.");
  console.log("  Contract Address:", contractAddress);
  console.log("  Network:", network.name);
  console.log("  Deployed At:", exportData.deployedAt);
}

main()
  .then(() => process.exit(0))
  .catch((e) => {
    console.error(e);
    process.exit(1);
  });
