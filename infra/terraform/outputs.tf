output "ip_publique" {
  description = "Adresse publique du cluster"
  value       = module.reseau.ip_publique
}

output "utilisateur_ssh" {
  value = module.machine.utilisateur
}

output "nom_machine" {
  value = module.machine.nom
}

output "groupe_ressources" {
  value = azurerm_resource_group.principal.name
}

output "cle_privee_ssh" {
  value     = tls_private_key.ssh.private_key_openssh
  sensitive = true
}

# Identifiants a recopier dans les variables GitHub (ce ne sont pas des secrets)
output "azure_client_id" {
  value = module.identite_github.client_id
}

output "azure_tenant_id" {
  value = data.azurerm_client_config.actuel.tenant_id
}

output "azure_subscription_id" {
  value = data.azurerm_client_config.actuel.subscription_id
}
