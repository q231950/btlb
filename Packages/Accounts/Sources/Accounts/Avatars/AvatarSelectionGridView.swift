//
//  AvatarSelectionGridView.swift
//  Accounts
//
//  Created by Martin Kim Dung-Pham on 25.05.25.
//

import SwiftUI

import AccessibilityIdentifiers
import LibraryUI

struct AvatarSelectionGridView: View {
    @ObservedObject var viewModel: AvatarSelectionViewModel
    @Namespace private var avatarNamespace
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    
    // Grid configuration
    private let columns = [
        GridItem(.flexible()),
        GridItem(.flexible()),
    ]
    
    private let availableAvatars: [String] = AccountTemplate.allCases.map(\.self.avatar.imageName)
    
    var body: some View {
        ScrollViewReader { scrollProxy in
            ScrollView {
                LazyVGrid(columns: columns, spacing: 30) {
                    ForEach(availableAvatars, id: \.self) { avatar in
                        let isSelected = viewModel.isSelected(imageName: avatar)

                        Button {
                            viewModel.onAvatarSelection(avatar)
                        } label: {
                            AvatarGridItem(
                                avatar: avatar,
                                isSelected: isSelected
                            )
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(AccountTemplate.avatarName(imageName: avatar) ?? "")
                        .accessibilityAddTraits(isSelected ? .isSelected : [])
                        .accessibilityIdentifier(AccessibilityIdentifier.Avatars.item(imageName: avatar))
                        .id(avatar)
                    }
                }
                .padding()
            }
            .onAppear {
                if let selectedAvatar = viewModel.currentlySelected?.imageName {
                    scrollProxy.scrollTo(selectedAvatar, anchor: .center)
                }
            }
            .onChange(of: viewModel.selectedTab) { _, newValue in
                if let selectedAvatar = newValue {
                    // Jumps without scrolling when Reduce Motion is on.
                    withAnimation(reduceMotion ? nil : .default) {
                        scrollProxy.scrollTo(selectedAvatar, anchor: .center)
                    }
                }
            }
        }
    }
}

// Grid item component for displaying an individual avatar
struct AvatarGridItem: View {

    let avatar: String
    let isSelected: Bool


    var body: some View {

        VStack {

            AvatarView(avatar, size: .standard)

                .overlay(

                    Circle()

                        .stroke(isSelected ? Color.accentColor : Color.clear, lineWidth: 3)

                )

                .padding(4)



            if isSelected {

                Image(systemName: "checkmark.circle.fill")

                    .foregroundColor(.accentColor)

                    // The selection is the button's selected trait.
                    .accessibilityHidden(true)

            }

        }

        .padding(12)

        .background(

            RoundedRectangle(cornerRadius: 12)

                .fill(isSelected ? Color.accentColor.opacity(0.1) : Color.clear)

        )

    }

}

// Preview for the grid view
#Preview {

    let viewModel = AvatarSelectionViewModel(

        currentlySelected: Avatar(imageName: "avatar-tiger"),

        onDismiss: {},

        avatarSelection: { _ in }

    )



    return AvatarSelectionGridView(viewModel: viewModel)

}
