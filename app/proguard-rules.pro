# App-specific R8 rules. Most libraries (Firebase, Room, Billing) ship consumer rules.
# Firestore maps member docs by hand in :core:remote (no reflection-based toObject()),
# so no keep rules are needed for DTOs. Add rules here only with a comment saying why.
