# The settings of the one environment, production (INF-10). Nothing here is secret.
# Personal details are NOT in this file because the repository is public. Give them in the
# git-ignored infra/personal.auto.tfvars (copy personal.auto.tfvars.example) or, in the pipeline, the
# GitHub secrets TF_VAR_ALERT_EMAIL, TF_VAR_MASTER_EMAIL, TF_VAR_MAIL_SENDER_ADDRESS and
# TF_VAR_BILLING_ACCOUNT_ID.

project_id           = "orchestrawebsite"
region               = "europe-west4"
state_bucket         = "orchestrawebsite-tfstate-soljazz"
github_repository    = "vandeven/orchestrawebsite"
github_owner_id      = "1215166" # the numbers GitHub puts in the identity of a job (HRD-12)
github_repository_id = "1440075518"
site_name            = "PLACEHOLDER_NAME"

# Until a domain exists the website runs on its default address. Set this when it does (HOS-5).
domain = ""
