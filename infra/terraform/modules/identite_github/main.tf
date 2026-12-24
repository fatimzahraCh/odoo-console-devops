terraform {
  required_version = ">= 1.9.0"

  required_providers {
    azurerm = {
      source  = "hashicorp/azurerm"
      version = "~> 4.81"
    }
  }
}

# GitHub Actions se connecte a Azure sans mot de passe : Azure fait confiance
# aux jetons temporaires de ce depot, pour ces trois environnements seulement
resource "azurerm_user_assigned_identity" "github" {
  name                = "id-${var.projet}-github"
  location            = var.region
  resource_group_name = var.groupe_ressources
  tags                = var.tags
}

resource "azurerm_federated_identity_credential" "dev" {
  name                      = "github-dev"
  user_assigned_identity_id = azurerm_user_assigned_identity.github.id
  audience                  = ["api://AzureADTokenExchange"]
  issuer                    = "https://token.actions.githubusercontent.com"
  subject                   = "${var.sujet_depot}:environment:dev"
}

# Azure refuse les creations simultanees sur une meme identite, d'ou les depends_on
resource "azurerm_federated_identity_credential" "recette" {
  name                      = "github-recette"
  user_assigned_identity_id = azurerm_user_assigned_identity.github.id
  audience                  = ["api://AzureADTokenExchange"]
  issuer                    = "https://token.actions.githubusercontent.com"
  subject                   = "${var.sujet_depot}:environment:recette"
  depends_on                = [azurerm_federated_identity_credential.dev]
}

resource "azurerm_federated_identity_credential" "prod" {
  name                      = "github-prod"
  user_assigned_identity_id = azurerm_user_assigned_identity.github.id
  audience                  = ["api://AzureADTokenExchange"]
  issuer                    = "https://token.actions.githubusercontent.com"
  subject                   = "${var.sujet_depot}:environment:prod"
  depends_on                = [azurerm_federated_identity_credential.recette]
}

# Moindre privilege : demarrer cette machine et y lancer une commande, rien d'autre
resource "azurerm_role_definition" "deploiement" {
  name        = "${var.projet}-deploiement"
  scope       = "/subscriptions/${var.abonnement_id}"
  description = "Demarrer la machine du cluster et y lancer un deploiement"

  permissions {
    actions = [
      "Microsoft.Compute/virtualMachines/read",
      "Microsoft.Compute/virtualMachines/instanceView/read",
      "Microsoft.Compute/virtualMachines/start/action",
      "Microsoft.Compute/virtualMachines/runCommand/action",
    ]
  }
}

resource "azurerm_role_assignment" "deploiement" {
  scope              = var.machine_id
  role_definition_id = azurerm_role_definition.deploiement.role_definition_resource_id
  principal_id       = azurerm_user_assigned_identity.github.principal_id
  principal_type     = "ServicePrincipal"
}

# Suivre l'avancement des operations demandees (lecture seule)
resource "azurerm_role_definition" "suivi" {
  name        = "${var.projet}-suivi-operations"
  scope       = "/subscriptions/${var.abonnement_id}"
  description = "Lire l'avancement des operations de calcul"

  permissions {
    actions = ["Microsoft.Compute/locations/operations/read"]
  }
}

resource "azurerm_role_assignment" "suivi" {
  scope              = "/subscriptions/${var.abonnement_id}"
  role_definition_id = azurerm_role_definition.suivi.role_definition_resource_id
  principal_id       = azurerm_user_assigned_identity.github.principal_id
  principal_type     = "ServicePrincipal"
}
