# Copy to personal.auto.tfvars (git-ignored) and fill in. OpenTofu reads it by itself for a local
# plan or apply. The repository is public: never commit the copy (infra/tests/static-policies.sh
# fails if one is committed). Use the same values as the GitHub secrets with the same names.

alert_email         = "tiesjens@gmail.com"      # where alerts go (LGG-16)
master_email        = "tiesjens@gmail.com"   # the master account (USR-14)
mail_sender_address = "tiesjens@gmail.com"      # the verified Brevo sender (HOS-21)
billing_account_id  = "012D58-35019F-B34122" # from: gcloud billing accounts list
