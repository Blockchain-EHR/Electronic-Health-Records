const { ethers, network } = require("hardhat");
const fs = require("fs");
const path = require("path");

async function main() {
  const [deployer] = await ethers.getSigners();

  console.log("Deploying with:", deployer.address);
  console.log("Network:", network.name);

  const Registry = await ethers.getContractFactory(
      "MedicalRecordRegistry"
  );

  const registry = await Registry.deploy(deployer.address);

  await registry.waitForDeployment();

  const contractAddress = await registry.getAddress();

  console.log("Deployed to:", contractAddress);

  const artifactPath = path.join(
      __dirname,
      "../artifacts/contracts/MedicalRecordRegistry.sol/MedicalRecordRegistry.json"
  );

  const artifact = JSON.parse(
      fs.readFileSync(artifactPath, "utf8")
  );

  const exportData = {
    contractAddress,
    abi: artifact.abi,
    network: network.name,
    deployedAt: new Date().toISOString(),
  };

  const backendTarget = path.join(
      __dirname,
      "../../backend/src/main/resources/contracts"
  );

  const exportTargets = [backendTarget];

  const frontendRoot = path.join(
      __dirname,
      "../../frontend"
  );

  const frontendPackageJson = path.join(
      frontendRoot,
      "package.json"
  );

  if (fs.existsSync(frontendPackageJson)) {
    exportTargets.push(
        path.join(frontendRoot, "src/contracts")
    );
  } else {
    console.log(
        "Frontend projesi bulunmadığı için frontend ABI export atlandı."
    );
  }

  exportTargets.forEach((directory) => {
    fs.mkdirSync(directory, {
      recursive: true,
    });

    fs.writeFileSync(
        path.join(
            directory,
            "MedicalRecordRegistry.json"
        ),
        JSON.stringify(exportData, null, 2)
    );

    console.log("ABI exported to:", directory);
  });

  console.log("\nDeploy tamamlandi.");
  console.log("Contract Address:", contractAddress);
  console.log("Network:", network.name);
  console.log("Deployed At:", exportData.deployedAt);
}

main()
    .then(() => process.exit(0))
    .catch((error) => {
      console.error(error);
      process.exit(1);
    });