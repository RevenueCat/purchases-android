require "cgi"

module PaparazziPaywallScreenshots
  def self.offering_id(path)
    encoded = File.basename(path)[/___([0-9A-Za-z%.-]+)___/, 1]
    raise "No offering ID found in #{File.basename(path)}" unless encoded

    CGI.unescape(encoded).force_encoding("UTF-8")
  end

  def self.verify!(resources_dir, images_dir)
    verify_templates!(resources_dir, Dir.glob(File.join(images_dir, "**", "*.png")))
  end

  def self.verify_and_split!(resources_dir, images_dir)
    variants, templates = Dir.glob(File.join(images_dir, "**", "*.png")).partition do |path|
      File.basename(path).include?("_PaywallDeviceProfileRecorder_")
    end
    verify_templates!(resources_dir, templates)
    [templates, variants]
  end

  def self.verify_templates!(resources_dir, images)
    require_relative "../../scripts/paywall_screenshot_coverage"

    PaywallScreenshotCoverage.verify!(
      resources_dir: resources_dir,
      images: images,
      platform: "android"
    ) { |path| offering_id(path) }
  end
end
