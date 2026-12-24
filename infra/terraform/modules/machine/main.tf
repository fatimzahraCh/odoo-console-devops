terraform {
  required_version = ">= 1.9.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.81"
    }
  }
}

resource "azurerm_network_interface" "cluster" {
  name                = "nic-${var.projet}"
  location            = var.region
  resource_group_name = var.groupe_ressources
  tags                = var.tags

  ip_configuration {
    name                          = "principale"
    subnet_id                     = var.sous_reseau_id
    private_ip_address_allocation = "Dynamic"
    public_ip_address_id          = var.ip_publique_id
  }
}

resource "azurerm_linux_virtual_machine" "cluster" {
  name                = "vm-${var.projet}"
  location            = var.region
  resource_group_name = var.groupe_ressources
  size                = var.taille
  tags                = var.tags

  admin_username                  = var.utilisateur
  disable_password_authentication = true
  network_interface_ids           = [azurerm_network_interface.cluster.id]

  secure_boot_enabled = true
  vtpm_enabled        = true

  admin_ssh_key {
    username   = var.utilisateur
    public_key = var.cle_publique_ssh
  }

  os_disk {
    caching              = "ReadWrite"
    storage_account_type = "StandardSSD_LRS"
  }

  source_image_reference {
    publisher = "Canonical"
    offer     = "ubuntu-24_04-lts"
    sku       = "server"
    version   = "latest"
  }
}

# Disque separe pour Kubernetes : images, bases de donnees, metriques et logs
resource "azurerm_managed_disk" "donnees" {
  name                 = "disk-${var.projet}-donnees"
  location             = var.region
  resource_group_name  = var.groupe_ressources
  storage_account_type = "StandardSSD_LRS"
  create_option        = "Empty"
  disk_size_gb         = var.taille_disque_donnees_go
  tags                 = var.tags
}

resource "azurerm_virtual_machine_data_disk_attachment" "donnees" {
  managed_disk_id    = azurerm_managed_disk.donnees.id
  virtual_machine_id = azurerm_linux_virtual_machine.cluster.id
  lun                = 0
  caching            = "ReadOnly"
}

resource "azurerm_dev_test_global_vm_shutdown_schedule" "economie" {
  virtual_machine_id    = azurerm_linux_virtual_machine.cluster.id
  location              = var.region
  enabled               = true
  daily_recurrence_time = var.heure_arret
  timezone              = "Morocco Standard Time"
  tags                  = var.tags

  notification_settings {
    enabled = false
  }
}
