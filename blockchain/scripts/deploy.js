import { network } from "hardhat";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

async function main() {
  const { ethers, networkName } = await network.create();

  const [deployer] = await ethers.getSigners();

  console.log("Deploying with:", deployer.address);
  console.log("Network:", networkName);

  const registry = await ethers.deployContract(
      "MedicalRecordRegistry",
      [deployer.address],
      deployer
  );

  console.log("Waiting for deployment confirmation...");

  await registry.waitForDeployment();

  const contractAddress = await registry.getAddress();

  console.log("Deployed to:", contractAddress);

  const artifactPath = path.join(
      __dirname,
      "../artifacts/contracts/MedicalRecordRegistry.sol/MedicalRecordRegistry.json"
  );

  if (!fs.existsSync(artifactPath)) {
    throw new Error(
        `Contract artifact bulunamadı: ${artifactPath}. Önce npm run compile çalıştır.`
    );
  }

  const artifact = JSON.parse(
      fs.readFileSync(artifactPath, "utf8")
  );

  const exportData = {
    contractAddress,
    abi: artifact.abi,
    network: networkName,
    deployedAt: new Date().toISOString()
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
        "Frontend projesi bulunmadığı için frontend ABI export işlemi atlandı."
    );
  }

  for (const directory of exportTargets) {
    fs.mkdirSync(directory, {
      recursive: true
    });

    const outputFile = path.join(
        directory,
        "MedicalRecordRegistry.json"
    );

    fs.writeFileSync(
        outputFile,
        JSON.stringify(exportData, null, 2),
        "utf8"
    );

    console.log("ABI exported to:", outputFile);
  }

  console.log("\nDeploy tamamlandı.");
  console.log("Contract Address:", contractAddress);
  console.log("Network:", networkName);
  console.log("Deployed At:", exportData.deployedAt);
}

main().catch((error) => {
  console.error("\nDeployment başarısız oldu:");
  console.error(error);

  process.exitCode = 1;
});