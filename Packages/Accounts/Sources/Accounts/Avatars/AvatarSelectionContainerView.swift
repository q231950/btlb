//
//  AvatarSelectionContainerView.swift
//  Accounts
//
//  Created on 25.05.25.
//

import SwiftUI

import AccessibilityIdentifiers
import LibraryUI

struct AvatarSelectionContainerView: View {
    @ObservedObject var viewModel: AvatarSelectionViewModel
    @AppStorage("avatarSelectionViewType") private var showGridView = true
    
    init(viewModel: AvatarSelectionViewModel) {
        self.viewModel = viewModel
    }
    
    public var body: some View {
        Group {
            if showGridView {
                AvatarSelectionGridView(viewModel: viewModel)
                    .toolbar {
                        ToolbarItem(placement: .automatic) {
                            Button {
                                showGridView.toggle()
                            } label: {
                                Image(systemName: "squares.below.rectangle")
                            }
                            .accessibilityLabel(Text("Switch to list view", bundle: .module))
                            // A short name to say with Voice Control, the label works too.
                            .accessibilityInputLabels([Text("list view button input label", bundle: .module), Text("Switch to list view", bundle: .module)])
                            .accessibilityIdentifier(AccessibilityIdentifier.Avatars.listView)
                        }
                    }
            } else {
                AvatarSelectionView(viewModel: viewModel)
                    .toolbar {
                        ToolbarItem(placement: .automatic) {
                            Button {
                                showGridView.toggle()
                            } label: {
                                Image(systemName: "rectangle.grid.2x2")
                            }
                            .accessibilityLabel(Text("Switch to grid view", bundle: .module))
                            // A short name to say with Voice Control, the label works too.
                            .accessibilityInputLabels([Text("grid view button input label", bundle: .module), Text("Switch to grid view", bundle: .module)])
                            .accessibilityIdentifier(AccessibilityIdentifier.Avatars.gridView)
                        }
                    }
            }
        }
        .navigationTitle(Text("Avatars", bundle: .module))
        .toolbar {
            ToolbarItem(placement: .topBarLeading) {
                Button(action: {
                    viewModel.dismiss()
                }) {
                    Text("Cancel", bundle: .localization)
                }
            }

            ToolbarItem(placement: .topBarTrailing) {
                Button(action: {
                    viewModel.saveAndDismiss()
                }) {
                    Text("Done", bundle: .localization)
                        .bold()
                }
                .disabled(viewModel.selectedTab == nil)
            }
        }
    }
}

#Preview {
    let viewModel = AvatarSelectionViewModel(
        currentlySelected: Avatar(imageName: "avatar-tiger"),
        onDismiss: {},
        avatarSelection: { _ in }
    )
    
    return NavigationStack {
        AvatarSelectionContainerView(viewModel: viewModel)
            .navigationTitle("Choose Avatar")
    }
}
