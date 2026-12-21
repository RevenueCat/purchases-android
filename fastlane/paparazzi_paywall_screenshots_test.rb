require "minitest/autorun"
require "tmpdir"
require_relative "paparazzi_paywall_screenshots"

class PaparazziPaywallScreenshotsTest < Minitest::Test
  def test_verifies_encoded_ids_in_nested_paparazzi_output
    Dir.mktmpdir do |root|
      File.write(File.join(root, "offerings_folders.index"), "fixtures")
      Dir.mkdir(File.join(root, "fixtures"))
      File.write(File.join(root, "fixtures", "offerings.json"),
                 '{"offerings":[{"identifier":"fill_50%","paywall_components":{}}]}')
      Dir.mkdir(File.join(root, "nested"))
      File.write(File.join(root, "nested", "preview[___fill%5F50%25___].png"), "image")
      assert_equal 1, PaparazziPaywallScreenshots.verify!(root, root)
    end
  end

  def test_rejects_unidentified_screenshot
    error = assert_raises(RuntimeError) { PaparazziPaywallScreenshots.offering_id("unknown.png") }
    assert_includes error.message, "No offering ID found in unknown.png"
  end

  def test_device_profiles_do_not_count_toward_template_coverage
    Dir.mktmpdir do |root|
      File.write(File.join(root, "offerings_folders.index"), "fixtures")
      Dir.mkdir(File.join(root, "fixtures"))
      File.write(File.join(root, "fixtures", "offerings.json"),
                 '{"offerings":[{"identifier":"lab","paywall_components":{}}]}')
      template = File.join(root, "preview[___lab___].png")
      profile = File.join(root, "package_PaywallDeviceProfileRecorder_renderProfile[lab--fold].png")
      File.write(profile, "image")
      error = assert_raises(RuntimeError) { PaparazziPaywallScreenshots.verify_and_split!(root, root) }
      assert_includes error.message, "Missing: lab"

      File.write(template, "image")
      assert_equal [[template], [profile]], PaparazziPaywallScreenshots.verify_and_split!(root, root)
      assert_raises(RuntimeError) { PaparazziPaywallScreenshots.verify!(root, root) }
    end
  end
end
