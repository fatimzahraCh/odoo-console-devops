output "nom" {
  value = azurerm_linux_virtual_machine.cluster.name
}

output "utilisateur" {
  value = var.utilisateur
}

output "id" {
  value = azurerm_linux_virtual_machine.cluster.id
}
