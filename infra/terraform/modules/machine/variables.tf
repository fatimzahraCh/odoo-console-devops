variable "projet" {
  type = string
}

variable "region" {
  type = string
}

variable "groupe_ressources" {
  type = string
}

variable "taille" {
  type = string
}

variable "sous_reseau_id" {
  type = string
}

variable "ip_publique_id" {
  type = string
}

variable "cle_publique_ssh" {
  type = string
}

variable "heure_arret" {
  type = string
}

variable "tags" {
  type = map(string)
}

variable "utilisateur" {
  type    = string
  default = "azureuser"
}

variable "taille_disque_donnees_go" {
  type    = number
  default = 64
}
