Media collector
================

This small Python tool downloads sample/open-source media to a local folder
structure suitable for use with the demo seeder.

Usage example (from the repo root):

```powershell
cd backend\tools
python collect_media.py --videos 20 --shorts 20 --images 50 --out ..\storage_seed
```

The script writes `manifest.csv` and `manifest.json` into the output folder.

Notes:
- The script uses public sample assets (Blender Foundation clips and picsum.photos).
- Downloading many files may consume significant bandwidth and disk space.
