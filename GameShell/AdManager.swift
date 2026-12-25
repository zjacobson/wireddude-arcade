import Foundation
// Ad seam — deliberately a no-op in the prototype and in ALL paid apps.
// To go live with a free sampler app: add the GoogleMobileAds pod/SPM,
// set showAds=true ONLY in that variant's Config.json, and present an
// interstitial from showInterstitial() on gameOver (never during gameplay).
// Paid $0.99/$1.99 apps: showAds=false — ads in a paid arcade game is the
// fastest route to 1-star reviews and refunds.
enum AdManager {
    private static var enabled = false
    static func configure(showAds: Bool) { enabled = showAds }
    static func showInterstitial() { guard enabled else { return } /* AdMob hook */ }
}
