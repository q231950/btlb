import Foundation
import SwiftUI

import ArchitectureX

import AccessibilityIdentifiers
import LibraryCore
import LibraryUI
import Localization
import Persistence
import BTLBSettings

public final class MoreSectionCoordinator: Coordinator {
    public var router: Router? = Router()
    private let entries: [Entry]

    public init(entries: [Entry]) {
        self.entries = entries
    }

    public var contentView: some View {
        let viewModel = MoreSectionViewModel(entries: entries)

        return MoreList(viewModel: viewModel)
            .navigationTitle(Localization.Titles.more)
            .navigationBarTitleDisplayMode(.large)
    }
}

/// The list of the More tab. It uses the navigation stack of the tab it is shown in, like the Accounts tab,
/// instead of a nested one, which can show two navigation bars and back buttons.
struct MoreList: View {
    @ObservedObject var viewModel: MoreSectionViewModel
    @Environment(\.dataStackProvider) var dataStackProvider

    var body: some View {
        List {
            Section {
                ForEach(viewModel.entries) { entry in
                    NavigationLink(value: entry) {
                        Text(entry.title)
                    }
                    .accessibilityIdentifier(entry.accessibilityIdentifier)
                }
            }
        }
        .navigationDestination(for: Entry.self) { entry in
            switch entry {
            case .about:
                AboutSectionCoordinator().contentView
            case .settings(let settingsService):
                SettingsSectionCoordinator(settingsService: settingsService, dataStackProvider: dataStackProvider)
                    .contentView
            case .openSource:
                OpenSourceSectionView()
            }
        }
    }
}

class MoreSectionViewModel: ObservableObject {
    @Published var entries: [Entry]

    init(entries: [Entry]) {
        self.entries = entries
    }
}

public enum Entry: Hashable, Identifiable {
    public static func == (lhs: Entry, rhs: Entry) -> Bool {
        lhs.id == rhs.id
    }

    public func hash(into hasher: inout Hasher) {
        hasher.combine(id)
    }

    public var id: String {
        title
    }
    case about
    case settings(any LibraryCore.SettingsService)
    case openSource

    var title: String {
        switch self {
        case .about:
            return Localization.Titles.about
        case .settings:
            return Localization.Titles.settings
        case .openSource:
            return String(localized: "Open Source", bundle: .module)
        }
    }

    var accessibilityIdentifier: String {
        switch self {
        case .about:
            return AccessibilityIdentifier.More.about
        case .settings:
            return AccessibilityIdentifier.More.settings
        case .openSource:
            return AccessibilityIdentifier.More.openSource
        }
    }
}

//#Preview {
//    NavigationStack {
//        MoreSectionCoordinator(entries: [.about])
//            .contentView
//    }
//}
