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
end
