output "sous_reseau_id" {
  # La machine n'est creee qu'une fois le pare-feu en place
  value      = azurerm_subnet.cluster.id
  depends_on = [azurerm_subnet_network_security_group_association.cluster]
}

output "ip_publique_id" {
  value = azurerm_public_ip.cluster.id
}

output "ip_publique" {
  value = azurerm_public_ip.cluster.ip_address
}
