variable "projet" {
  type = string
}

variable "region" {
  type = string
}

variable "groupe_ressources" {
  type = string
}

variable "abonnement_id" {
  type = string
}

variable "machine_id" {
  type = string
}

variable "sujet_depot" {
  description = "Identite du depot GitHub, avec ses numeros permanents : repo:NOM@ID/DEPOT@ID"
  type        = string
}

variable "tags" {
  type = map(string)
}
