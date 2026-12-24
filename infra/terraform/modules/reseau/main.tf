terraform {
  required_version = ">= 1.9.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.81"
    }
  }
}

resource "azurerm_virtual_network" "principal" {
  name                = "vnet-${var.projet}"
  location            = var.region
  resource_group_name = var.groupe_ressources
  address_space       = ["10.10.0.0/16"]
  tags                = var.tags
}

resource "azurerm_subnet" "cluster" {
  name                 = "snet-cluster"
  resource_group_name  = var.groupe_ressources
  virtual_network_name = azurerm_virtual_network.principal.name
  address_prefixes     = ["10.10.1.0/24"]
}

resource "azurerm_network_security_group" "cluster" {
  name                = "nsg-${var.projet}"
  location            = var.region
  resource_group_name = var.groupe_ressources
  tags                = var.tags

  # Le port 6443 (API Kubernetes) reste ferme : on y accede par un tunnel SSH
  security_rule {
    name                       = "ssh-admin"
    priority                   = 100
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_range     = "22"
    source_address_prefix      = "${var.ip_admin}/32"
    destination_address_prefix = "*"
  }

  security_rule {
    name                       = "web"
    priority                   = 110
    direction                  = "Inbound"
    access                     = "Allow"
    protocol                   = "Tcp"
    source_port_range          = "*"
    destination_port_ranges    = ["80", "443"]
    source_address_prefix      = "Internet"
    destination_address_prefix = "*"
  }
}

resource "azurerm_subnet_network_security_group_association" "cluster" {
  subnet_id                 = azurerm_subnet.cluster.id
  network_security_group_id = azurerm_network_security_group.cluster.id
}

resource "azurerm_public_ip" "cluster" {
  name                = "pip-${var.projet}"
  location            = var.region
  resource_group_name = var.groupe_ressources
  allocation_method   = "Static"
  sku                 = "Standard"
  tags                = var.tags
}
