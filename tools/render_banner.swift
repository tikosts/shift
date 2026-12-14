// Renders the Android TV home-screen banner (320 x 180 px, xhdpi) from the SHIFT logo spec
// in design/shift-prototype.html: a 2x2 mark (coral, sun, mint, empty well) + "SHIFT" in
// Space Grotesk 700 with +6% tracking, on the ink background.
//
// Usage (from the repo root):
//   swift tools/render_banner.swift app/src/main/res/font/space_grotesk_bold.ttf \
//       app/src/main/res/drawable-xhdpi/banner.png
import AppKit
import CoreText

let args = CommandLine.arguments
guard args.count == 3 else {
    FileHandle.standardError.write("usage: render_banner.swift <space_grotesk_bold.ttf> <out.png>\n".data(using: .utf8)!)
    exit(2)
}
let fontURL = URL(fileURLWithPath: args[1]) as CFURL
let outURL = URL(fileURLWithPath: args[2])

func rgb(_ hex: UInt32, _ a: CGFloat = 1) -> CGColor {
    CGColor(srgbRed: CGFloat((hex >> 16) & 0xFF) / 255, green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255, alpha: a)
}
let ink = rgb(0x12131C), cream = rgb(0xF7F4EE)
let coral = rgb(0xFF7A6B), sun = rgb(0xFFC94A), mint = rgb(0x43D6A1), hairline = rgb(0x3A4352)

guard let descs = CTFontManagerCreateFontDescriptorsFromURL(fontURL) as? [CTFontDescriptor], let desc = descs.first else {
    FileHandle.standardError.write("cannot load font\n".data(using: .utf8)!); exit(1)
}

let width = 320, height = 180
let ctx = CGContext(data: nil, width: width, height: height, bitsPerComponent: 8, bytesPerRow: 0,
                    space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
ctx.setFillColor(ink)
ctx.fill(CGRect(x: 0, y: 0, width: width, height: height))

// Proportions from the prototype logo: mark cell 13, gap 2.5, radius 3, mark-to-text gap 12, text 32.
let textSize: CGFloat = 58
let unit = textSize / 32
let cell = 13 * unit, gap = 2.5 * unit, radius = 3 * unit, markGap = 12 * unit
let font = CTFontCreateWithFontDescriptor(desc, textSize, nil)
let attrs: [NSAttributedString.Key: Any] = [
    .init(kCTFontAttributeName as String): font,
    .init(kCTForegroundColorAttributeName as String): cream,
    .init(kCTKernAttributeName as String): textSize * 0.06,
]
let line = CTLineCreateWithAttributedString(NSAttributedString(string: "SHIFT", attributes: attrs))
var ascent: CGFloat = 0, descent: CGFloat = 0, leading: CGFloat = 0
// Drop the trailing kern so the block is optically centred.
let textWidth = CGFloat(CTLineGetTypographicBounds(line, &ascent, &descent, &leading)) - textSize * 0.06
let capHeight = CTFontGetCapHeight(font)

let markSize = cell * 2 + gap
let total = markSize + markGap + textWidth
let originX = (CGFloat(width) - total) / 2
let centerY = CGFloat(height) / 2

// Mark (CoreGraphics origin is bottom-left: row 0 is the top row).
func cellRect(_ col: Int, _ row: Int) -> CGRect {
    CGRect(x: originX + CGFloat(col) * (cell + gap),
           y: centerY + markSize / 2 - CGFloat(row + 1) * cell - CGFloat(row) * gap,
           width: cell, height: cell)
}
for (col, row, color) in [(0, 0, coral), (1, 0, sun), (0, 1, mint)] {
    ctx.addPath(CGPath(roundedRect: cellRect(col, row), cornerWidth: radius, cornerHeight: radius, transform: nil))
    ctx.setFillColor(color)
    ctx.fillPath()
}
let empty = cellRect(1, 1).insetBy(dx: 0.5 * unit, dy: 0.5 * unit)
ctx.addPath(CGPath(roundedRect: empty, cornerWidth: radius, cornerHeight: radius, transform: nil))
ctx.setStrokeColor(hairline)
ctx.setLineWidth(1 * unit)
ctx.strokePath()

// Wordmark, cap height centred on the mark.
ctx.textPosition = CGPoint(x: originX + markSize + markGap, y: centerY - capHeight / 2)
CTLineDraw(line, ctx)

let rep = NSBitmapImageRep(cgImage: ctx.makeImage()!)
try! rep.representation(using: .png, properties: [:])!.write(to: outURL)
print("wrote \(outURL.path) \(width)x\(height)")
