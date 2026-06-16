import "dotenv/config";

import {
  configVariable,
  defineConfig
} from "hardhat/config";

import hardhatToolboxMochaEthers
  from "@nomicfoundation/hardhat-toolbox-mocha-ethers";

export default defineConfig({
  plugins: [
    hardhatToolboxMochaEthers
  ],

  solidity: {
    version: "0.8.20",

    settings: {
      optimizer: {
        enabled: true,
        runs: 200
      }
    }
  },

  networks: {
    hardhat: {
      type: "edr-simulated",
      chainType: "l1",
      chainId: 31337
    },

    localhost: {
      type: "http",
      chainType: "l1",
      url: "http://127.0.0.1:8545",
      chainId: 31337
    },

    sepolia: {
      type: "http",
      chainType: "l1",
      url: configVariable("SEPOLIA_RPC_URL"),
      accounts: [
        configVariable("DEPLOYER_PRIVATE_KEY")
      ],
      chainId: 11155111
    }
  }
});