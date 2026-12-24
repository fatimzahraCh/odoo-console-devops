# Execute par "odoo shell" : "env" est fourni par Odoo.
import os

from odoo.addons.base.models.res_users import INDEX_SIZE, KEY_CRYPT_CONTEXT

admin = env.ref("base.user_admin")
parametres = env["ir.config_parameter"].sudo()

# Remplace admin/admin une seule fois : un changement fait ensuite dans Odoo est conserve
if not parametres.get_param("odoo_console.admin_initialise"):
    admin.write({"password": os.environ["ODOO_ADMIN_PASSWORD"]})
    parametres.set_param("odoo_console.admin_initialise", "1")

# La cle vient du secret Kubernetes ; Odoo n'en garde que l'empreinte
cle = os.environ["ODOO_API_KEY"]
env.cr.execute("DELETE FROM res_users_apikeys WHERE name = 'odoo-console'")
env.cr.execute(
    "INSERT INTO res_users_apikeys (name, user_id, scope, index, key) VALUES (%s, %s, %s, %s, %s)",
    ["odoo-console", admin.id, "rpc", cle[:INDEX_SIZE], KEY_CRYPT_CONTEXT.hash(cle)],
)
env.cr.commit()
