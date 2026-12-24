locals {
  tags = {
    projet = var.projet
    gere   = "terraform"
  }
}

resource "azurerm_resource_group" "principal" {
  name     = "rg-${var.projet}"
  location = var.region
  tags     = local.tags
}

# Cle SSH generee par Terraform : elle reste dans l'etat distant prive, jamais dans Git
resource "tls_private_key" "ssh" {
  algorithm = "ED25519"
}

module "reseau" {
  source = "./modules/reseau"

  projet            = var.projet
  region            = azurerm_resource_group.principal.location
  groupe_ressources = azurerm_resource_group.principal.name
  ip_admin          = var.ip_admin
  tags              = local.tags
}

module "machine" {
  source = "./modules/machine"

  projet            = var.projet
  region            = azurerm_resource_group.principal.location
  groupe_ressources = azurerm_resource_group.principal.name
  taille            = var.taille_vm
  sous_reseau_id    = module.reseau.sous_reseau_id
  ip_publique_id    = module.reseau.ip_publique_id
  cle_publique_ssh  = tls_private_key.ssh.public_key_openssh
  heure_arret       = var.heure_arret
  tags              = local.tags
}

data "azurerm_client_config" "actuel" {}

module "identite_github" {
  source = "./modules/identite_github"

  projet            = var.projet
  region            = azurerm_resource_group.principal.location
  groupe_ressources = azurerm_resource_group.principal.name
  abonnement_id     = data.azurerm_client_config.actuel.subscription_id
  machine_id        = module.machine.id
  sujet_depot       = var.sujet_depot_github
  tags              = local.tags
}
