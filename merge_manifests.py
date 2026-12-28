#!/usr/bin/env python3
"""Merge AAR manifests into the app manifest (manual build, no Gradle).
Usage: merge_manifests.py <app_manifest> <out_manifest> <aar_dir_extracted...>
Each extracted dir contains AndroidManifest.xml. ${applicationId} is
replaced with the app package. Duplicate components (same tag+name)
are merged by combining their child elements (meta-data etc.).
"""
import sys, os, copy
import xml.etree.ElementTree as ET

ANDROID = 'http://schemas.android.com/apk/res/android'
TOOLS = 'http://schemas.android.com/tools'
ET.register_namespace('android', ANDROID)
ET.register_namespace('tools', TOOLS)
PKG = 'com.layth.abedtranslate'

def aname(el):
    return el.get(f'{{{ANDROID}}}name')

def subst(el):
    for k, v in list(el.attrib.items()):
        if '${applicationId}' in v:
            el.set(k, v.replace('${applicationId}', PKG))
    for c in el:
        subst(c)

def main():
    app_manifest, out = sys.argv[1], sys.argv[2]
    aar_dirs = sys.argv[3:]
    tree = ET.parse(app_manifest)
    root = tree.getroot()
    app = root.find('application')
    assert app is not None
    # index existing
    perms = {aname(e) for e in root.findall('uses-permission')}
    comps = {}
    for e in list(app):
        if aname(e):
            comps[(e.tag, aname(e))] = e
    packages = []
    for d in aar_dirs:
        mf = os.path.join(d, 'AndroidManifest.xml')
        if not os.path.exists(mf):
            continue
        try:
            r = ET.parse(mf).getroot()
        except ET.ParseError as e:
            print('skip manifest', mf, e); continue
        pkg = r.get('package')
        if pkg:
            packages.append(pkg)
        for e in r.findall('uses-permission'):
            subst(e)
            if aname(e) not in perms:
                perms.add(aname(e))
                root.insert(0, copy.deepcopy(e))
        for e in r.findall('permission'):
            subst(e)
            if aname(e) not in perms:
                perms.add(aname(e))
                root.insert(0, copy.deepcopy(e))
        lib_app = r.find('application')
        if lib_app is None:
            continue
        for e in list(lib_app):
            # drop tools:node="remove" entries
            if e.get(f'{{{TOOLS}}}node') == 'remove':
                continue
            subst(e)
            key = (e.tag, aname(e))
            if key in comps and aname(e):
                existing = comps[key]
                have = {(c.tag, aname(c)) for c in existing}
                for c in list(e):
                    if (c.tag, aname(c)) not in have:
                        existing.append(copy.deepcopy(c))
            else:
                new = copy.deepcopy(e)
                app.append(new)
                if aname(e):
                    comps[key] = new
    tree.write(out, encoding='utf-8', xml_declaration=True)
    print('extra-packages:', ':'.join(sorted(set(packages))))

if __name__ == '__main__':
    main()
