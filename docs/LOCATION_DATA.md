# Maharashtra location snapshot

Source: Government of Maharashtra, Department of Land Records [Common Village Master](https://mahavillages.mahabhumi.gov.in/), public jurisdiction selector. Retrieved 13 December 2026.

`tools/update_locations.py` fetches the public district list and each district's taluka selector, trims whitespace, checks non-empty unique taluka lists and checks that 36 unique district codes exist. The same JSON is bundled in Android assets and imported by the backend validator, so selection and server validation use the same snapshot. No location service is called by the installed app.

The source returned 35 district records for the rural land-record workflow. Mumbai City's single Mumbai taluka was added as an urban supplement, bringing the snapshot to 36 districts and 358 taluka/office selector entries. The Mumbai Suburban display spelling was corrected from the source's `मंबई उपनगर` to `मुंबई उपनगर`. Codes are source registry codes, **not asserted to be LGD codes**. The selector may include source-specific land-record office distinctions. [Mumbai Suburban's district portal](https://mumbaisuburban.gov.in/en/tehsil/) provides the administrative tehsil reference.

Geographic proper names remain in Marathi when the UI language is English. Labels, controls, notifications and errors are translated. Keep this dataset under review for official renames and newly created talukas. Run the maintenance script, inspect the diff against the official directory and rebuild both backend and Android together. Do not silently rename values already used by live clusters without a migration.
