variable "projet" {
  description = "Prefixe des ressources"
  type        = string
  default     = "odoo-console"
}

variable "region" {
  description = "Region Azure (limitee par l'abonnement Azure for Students)"
  type        = string
  default     = "francecentral"

  validation {
    condition     = contains(["francecentral", "spaincentral", "germanywestcentral", "norwayeast", "switzerlandnorth"], var.region)
    error_message = "Region non autorisee par l'abonnement etudiant."
  }
}

variable "taille_vm" {
  description = "Taille de la machine : 4 vCPU et 16 Go pour les 3 environnements et le monitoring"
  type        = string
  default     = "Standard_B4as_v2"
}

variable "ip_admin" {
  description = "Adresse IP autorisee en SSH, detectee par scripts/cloud-up.sh"
  type        = string

  validation {
    condition     = can(cidrnetmask("${var.ip_admin}/32")) && var.ip_admin != "0.0.0.0"
    error_message = "ip_admin doit etre une adresse IPv4 precise."
  }
}

variable "heure_arret" {
  description = "Arret automatique quotidien de la machine (HHMM, heure du Maroc), pour economiser le credit"
  type        = string
  default     = "2300"
}

variable "sujet_depot_github" {
  description = "Depot autorise a deployer : repo:NOM@ID/DEPOT@ID, lu par scripts/cloud-env.sh"
  type        = string

  validation {
    condition     = can(regex("^repo:[^@/:*]+@[0-9]+/[^@/:*]+@[0-9]+$", var.sujet_depot_github))
    error_message = "Format attendu : repo:NOM@ID/DEPOT@ID."
  }
}
