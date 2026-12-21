require "cgi"

module PaparazziPaywallScreenshots
  def self.offering_id(path)
    encoded = File.basename(path)[/___([0-9A-Za-z%.-]+)___/, 1]
    raise "No offering ID found in #{File.basename(path)}" unless encoded

    CGI.unescape(encoded).force_encoding("UTF-8")
  end

  def self.verify!(resources_dir, images_dir)
    require_relative "../../scripts/paywall_screenshot_coverage"

    PaywallScreenshotCoverage.verify!(
      resources_dir: resources_dir,
      images: Dir.glob(File.join(images_dir, "**", "*.png")),
      platform: "android"
    ) { |path| offering_id(path) }
  end
end
