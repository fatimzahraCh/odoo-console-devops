terraform {
  required_version = ">= 1.9.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.81"
    }
    tls = {
      source  = "hashicorp/tls"
      version = "~> 4.4"
    }
  }

  # Etat distant dans Azure Storage. Le verrou est automatique (bail sur le blob).
  # Les valeurs sont fournies par scripts/cloud-up.sh.
  backend "azurerm" {}
}

provider "azurerm" {
  # Les fournisseurs Azure necessaires sont enregistres par scripts/cloud-up.sh
  resource_provider_registrations = "none"
  features {}
}
